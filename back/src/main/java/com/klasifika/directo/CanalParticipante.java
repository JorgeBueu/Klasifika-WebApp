package com.klasifika.directo;

import com.klasifika.service.CambioCompeticion;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Canal en directo (Server-Sent Events) de la clasificación para el participante (spec 010, RF13,
 * RF14, RF23, RF30, RF33). Es una clase aparte de {@link CanalDirecto}, la del organizador, porque
 * las reglas son otras: filtro por equipo y por visibilidad, agrupación de avisos, validación de la
 * sesión en cada envío y cierre al publicar. Los avisos no llevan datos de nadie, solo tipos: el
 * cliente vuelve a leer con la API normal, que comprueba todos los permisos otra vez.
 */
@Component
public class CanalParticipante {

    /** Red de seguridad: el cliente reconecta solo (D26 de la 009). */
    private static final long TIEMPO_MAXIMO_MS = Duration.ofHours(1).toMillis();
    /** RF33, D67: como mucho un aviso por segundo y suscripción. */
    private static final long AGRUPACION_MS = 1000;
    /** "Todavía no se ha enviado nada" (con margen para que la suma no desborde). */
    private static final long NUNCA = Long.MIN_VALUE / 2;

    /** Qué ha cambiado, tal como lo ve el cliente en {@code {"tipos":[...]}}. */
    enum TipoAviso {
        EQUIPO, COMPETICION, VISIBILIDAD;

        String json() {
            return "\"" + name().toLowerCase() + "\"";
        }
    }

    /** Una conexión abierta. Los campos sin "volatile" solo se tocan con el cerrojo de la suscripción. */
    private static final class Suscripcion {
        final long participanteId;
        final long equipoId;
        final String resumen;
        final SseEmitter emisor;
        final Set<TipoAviso> pendientes = EnumSet.noneOf(TipoAviso.class);
        long ultimoEnvio = NUNCA;
        boolean envioPendiente;
        volatile ScheduledFuture<?> envioProgramado;
        volatile ScheduledFuture<?> cierre;
        volatile boolean cerrada;

        Suscripcion(long participanteId, long equipoId, String resumen, SseEmitter emisor) {
            this.participanteId = participanteId;
            this.equipoId = equipoId;
            this.resumen = resumen;
            this.emisor = emisor;
        }
    }

    private final Map<Long, Set<Suscripcion>> porCompeticion = new ConcurrentHashMap<>();
    private final Executor envios;
    private final ScheduledExecutorService programador;
    private final LongFunction<SseEmitter> fabrica;
    private final LongSupplier milis;
    private final Predicate<String> sesionVigente;

    @Autowired
    public CanalParticipante(SesionesVigentes sesiones) {
        this(Executors.newVirtualThreadPerTaskExecutor(),
                Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread hilo = new Thread(r, "canal-participante-tareas");
                    hilo.setDaemon(true);
                    return hilo;
                }),
                SseEmitter::new, System::currentTimeMillis, sesiones::vigente);
    }

    /** Constructor para los tests: ejecutores, fábrica de emisores, reloj de milisegundos y sesiones a medida. */
    CanalParticipante(Executor envios, ScheduledExecutorService programador, LongFunction<SseEmitter> fabrica,
                      LongSupplier milis, Predicate<String> sesionVigente) {
        this.envios = envios;
        this.programador = programador;
        this.fabrica = fabrica;
        this.milis = milis;
        this.sesionVigente = sesionVigente;
    }

    /**
     * Registra una suscripción y le manda "listo". Quien llama ya comprobó la sesión y el estado de
     * la competición. Con {@code fin} (periodo de solo lectura) programa el cierre para ese instante.
     *
     * @param resumen el resumen SHA-256 del token de sesión, para volver a comprobarla en cada envío
     */
    public SseEmitter abrir(long competicionId, long participanteId, long equipoId, String resumen, Instant fin) {
        SseEmitter emisor = fabrica.apply(TIEMPO_MAXIMO_MS);
        Suscripcion s = new Suscripcion(participanteId, equipoId, resumen, emisor);
        porCompeticion.computeIfAbsent(competicionId, k -> ConcurrentHashMap.newKeySet()).add(s);
        emisor.onCompletion(() -> quitar(competicionId, s));
        emisor.onError(e -> quitar(competicionId, s));
        emisor.onTimeout(() -> {
            quitar(competicionId, s);
            emisor.complete();
        });
        if (fin != null) {
            long espera = Math.max(0, fin.toEpochMilli() - milis.getAsLong());
            s.cierre = programador.schedule(() -> cerrar(competicionId, s), espera, TimeUnit.MILLISECONDS);
        }
        try {
            emisor.send(SseEmitter.event().name("listo").data("{}"));   // antes de conectar, queda guardado
        } catch (IOException | RuntimeException e) {
            quitar(competicionId, s);
        }
        return emisor;
    }

    /** Se llama después del commit de la transacción que publicó el cambio (D33 de la 009). */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alCambiar(CambioCompeticion cambio) {
        Long id = cambio.competicionId();
        switch (cambio.tipo()) {
            case CAMBIO -> {
                Set<Suscripcion> destino = porCompeticion.get(id);
                if (destino == null) {
                    return;
                }
                for (Suscripcion s : List.copyOf(destino)) {
                    boolean propio = cambio.equipoId() != null && s.equipoId == cambio.equipoId();
                    if (propio) {
                        encolar(id, s, EnumSet.of(TipoAviso.EQUIPO, TipoAviso.COMPETICION));
                    } else if (!cambio.oculta()) {      // D51: con la clasificación oculta, lo ajeno no llega
                        encolar(id, s, EnumSet.of(TipoAviso.COMPETICION));
                    }
                }
            }
            case VISIBILIDAD -> {
                Set<Suscripcion> destino = porCompeticion.get(id);
                if (destino != null) {
                    for (Suscripcion s : List.copyOf(destino)) {
                        encolar(id, s, EnumSet.of(TipoAviso.VISIBILIDAD));
                    }
                }
            }
            // D66: al publicar, un último aviso de visibilidad sin esperar y se cierra todo
            case PUBLICADA -> cerrarTodas(id, () -> SseEmitter.event().name("cambio")
                    .data("{\"tipos\":[" + TipoAviso.VISIBILIDAD.json() + "]}"));
            // al finalizar, el estado sin esperar (lo pendiente se descarta: el cliente relee todo) y se cierra
            case FINALIZADA -> cerrarTodas(id, () -> SseEmitter.event().name("estado")
                    .data("{\"estado\":\"FINALIZADA\"}"));
        }
    }

    /** Un comentario SSE (":") a cada suscripción cada 25 s, si su sesión sigue valiendo; si no, se cierra. */
    @Scheduled(fixedRate = 25_000)
    public void latido() {
        porCompeticion.forEach((id, suscripciones) -> {
            for (Suscripcion s : List.copyOf(suscripciones)) {
                envios.execute(() -> latir(id, s));
            }
        });
    }

    /** Número de suscripciones abiertas de una competición (para los tests). */
    public int suscriptores(long competicionId) {
        Set<Suscripcion> s = porCompeticion.get(competicionId);
        return s == null ? 0 : s.size();
    }

    @PreDestroy
    void parar() {
        programador.shutdownNow();
    }

    // --- agrupación (RF33, D67) ---

    /**
     * Anota los tipos pendientes. Si no hay un envío ya en marcha, el aviso sale enseguida cuando
     * pasó más de un segundo desde el anterior y, si no, se programa para el final de ese segundo.
     * Los avisos que lleguen entremedias se suman a los pendientes y salen juntos.
     */
    private void encolar(Long competicionId, Suscripcion s, Set<TipoAviso> tipos) {
        boolean ahora = false;
        synchronized (s) {
            if (s.cerrada) {
                return;
            }
            s.pendientes.addAll(tipos);
            if (s.envioPendiente) {
                return;
            }
            s.envioPendiente = true;
            long espera = Math.max(0, s.ultimoEnvio + AGRUPACION_MS - milis.getAsLong());
            if (espera == 0) {
                ahora = true;
            } else {
                s.envioProgramado = programador.schedule(
                        () -> envios.execute(() -> volcar(competicionId, s)), espera, TimeUnit.MILLISECONDS);
            }
        }
        if (ahora) {
            envios.execute(() -> volcar(competicionId, s));
        }
    }

    /** Envía los tipos acumulados en un solo "cambio", si la sesión sigue valiendo (RF14); si no, cierra. */
    private void volcar(Long competicionId, Suscripcion s) {
        Set<TipoAviso> tipos;
        synchronized (s) {
            if (s.cerrada) {
                return;
            }
            s.envioPendiente = false;
            s.envioProgramado = null;
            if (s.pendientes.isEmpty()) {
                return;
            }
            tipos = EnumSet.copyOf(s.pendientes);
            s.pendientes.clear();
            s.ultimoEnvio = milis.getAsLong();
        }
        // la consulta a la base de datos se hace sin tener tomado el cerrojo
        if (!sesionVigente.test(s.resumen)) {
            cerrar(competicionId, s);
            return;
        }
        String lista = tipos.stream().map(TipoAviso::json).collect(Collectors.joining(","));
        try {
            s.emisor.send(SseEmitter.event().name("cambio").data("{\"tipos\":[" + lista + "]}"));
        } catch (IOException | RuntimeException e) {
            quitar(competicionId, s);
        }
    }

    private void latir(Long competicionId, Suscripcion s) {
        if (s.cerrada) {
            return;
        }
        if (!sesionVigente.test(s.resumen)) {
            cerrar(competicionId, s);
            return;
        }
        try {
            s.emisor.send(SseEmitter.event().comment("latido"));
        } catch (IOException | RuntimeException e) {
            quitar(competicionId, s);
        }
    }

    // --- cierres ---

    /** PUBLICADA y FINALIZADA: se saca el conjunto del mapa, se descarta lo pendiente, se avisa y se cierra. */
    private void cerrarTodas(Long competicionId, Supplier<SseEmitter.SseEventBuilder> evento) {
        Set<Suscripcion> todas = porCompeticion.remove(competicionId);
        if (todas == null) {
            return;
        }
        for (Suscripcion s : List.copyOf(todas)) {
            synchronized (s) {
                s.cerrada = true;
                s.pendientes.clear();
            }
            cancelar(s.envioProgramado);
            envios.execute(() -> {
                try {
                    s.emisor.send(evento.get());
                } catch (IOException | RuntimeException e) {
                    // el navegador ya se había ido: solo queda cerrar
                } finally {
                    cancelar(s.cierre);
                    s.emisor.complete();
                }
            });
        }
    }

    /** Cierra una suscripción sin enviar nada más (sesión caída o fin del plazo de solo lectura). */
    private void cerrar(Long competicionId, Suscripcion s) {
        quitar(competicionId, s);
        s.emisor.complete();
    }

    /**
     * Retira la suscripción. Sin cerrojos a propósito: la llaman los avisos del emisor, que pueden
     * estar dentro de su propio cerrojo.
     */
    private void quitar(Long competicionId, Suscripcion s) {
        s.cerrada = true;
        cancelar(s.cierre);
        cancelar(s.envioProgramado);
        porCompeticion.computeIfPresent(competicionId, (k, conjunto) -> {
            conjunto.remove(s);
            return conjunto.isEmpty() ? null : conjunto;
        });
    }

    private static void cancelar(ScheduledFuture<?> tarea) {
        if (tarea != null) {
            tarea.cancel(false);
        }
    }
}
