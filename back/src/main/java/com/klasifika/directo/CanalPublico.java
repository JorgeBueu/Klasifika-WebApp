package com.klasifika.directo;

import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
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
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Canal en directo (Server-Sent Events) de la clasificación pública, sin credencial (spec 011, RF6,
 * RF7, RF31; D46, D50, D55, D60). Es una clase aparte de {@link CanalParticipante} porque las reglas
 * son otras: no hay sesión que validar, solo hay dos tipos de aviso (clasificación y visibilidad),
 * hay un máximo de conexiones por competición y se cierra al eliminar la competición. Los avisos no
 * llevan datos de nadie, solo tipos: el cliente vuelve a leer con la API pública.
 */
@Component
public class CanalPublico {

    /** D55: conexiones abiertas a la vez por competición; la 501.ª recibe DIRECTO_COMPLETO (503). */
    public static final int MAXIMO_POR_COMPETICION = 500;

    /** Red de seguridad: el cliente reconecta solo (D26 de la 009). */
    private static final long TIEMPO_MAXIMO_MS = Duration.ofHours(1).toMillis();
    /** Como mucho un aviso por segundo y suscripción (RF33 de la 010). */
    private static final long AGRUPACION_MS = 1000;
    /** "Todavía no se ha enviado nada" (con margen para que la suma no desborde). */
    private static final long NUNCA = Long.MIN_VALUE / 2;

    /** Qué ha cambiado, tal como lo ve el cliente en {@code {"tipos":[...]}}. */
    enum TipoAviso {
        CLASIFICACION, VISIBILIDAD;

        String json() {
            return "\"" + name().toLowerCase() + "\"";
        }
    }

    /** Una conexión abierta. Los campos sin "volatile" solo se tocan con el cerrojo de la suscripción. */
    private static final class Suscripcion {
        final SseEmitter emisor;
        final Set<TipoAviso> pendientes = EnumSet.noneOf(TipoAviso.class);
        long ultimoEnvio = NUNCA;
        boolean envioPendiente;
        volatile ScheduledFuture<?> envioProgramado;
        volatile ScheduledFuture<?> cierre;
        volatile boolean cerrada;

        Suscripcion(SseEmitter emisor) {
            this.emisor = emisor;
        }
    }

    private final Map<Long, Set<Suscripcion>> porCompeticion = new ConcurrentHashMap<>();
    private final Executor envios;
    private final ScheduledExecutorService programador;
    private final LongFunction<SseEmitter> fabrica;
    private final LongSupplier milis;
    private final int maximo;

    /** El máximo se puede cambiar con {@code klasifika.directo.publico.maximo} (los tests de integración usan 2). */
    @Autowired
    public CanalPublico(@Value("${klasifika.directo.publico.maximo:" + MAXIMO_POR_COMPETICION + "}") int maximo) {
        this(Executors.newVirtualThreadPerTaskExecutor(),
                Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread hilo = new Thread(r, "canal-publico-tareas");
                    hilo.setDaemon(true);
                    return hilo;
                }),
                SseEmitter::new, System::currentTimeMillis, maximo);
    }

    /** Constructor para los tests: ejecutores, fábrica de emisores, reloj de milisegundos y máximo a medida. */
    CanalPublico(Executor envios, ScheduledExecutorService programador, LongFunction<SseEmitter> fabrica,
                 LongSupplier milis, int maximo) {
        this.envios = envios;
        this.programador = programador;
        this.fabrica = fabrica;
        this.milis = milis;
        this.maximo = maximo;
    }

    /**
     * Registra una suscripción y le manda "listo". Quien llama ya comprobó el estado de la competición.
     * Con {@code fin} (FINALIZADA oculta) programa el cierre para ese instante (RF6).
     *
     * @throws NegocioException 503 DIRECTO_COMPLETO si ya hay el máximo abierto; no se crea el emisor
     *                          y las suscripciones abiertas no se tocan (RF31)
     */
    public SseEmitter abrir(long competicionId, Instant fin) {
        Suscripcion s = registrar(competicionId);
        SseEmitter emisor = s.emisor;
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

    /**
     * Comprueba el máximo y añade la suscripción dentro del mismo cerrojo del conjunto de la
     * competición: dos aperturas a la vez no pueden pasarse del máximo. Si otro hilo retiró el
     * conjunto del mapa mientras tanto (competición cerrada o conjunto vacío), se vuelve a empezar.
     */
    private Suscripcion registrar(long competicionId) {
        while (true) {
            Set<Suscripcion> conjunto = porCompeticion.computeIfAbsent(competicionId, k -> ConcurrentHashMap.newKeySet());
            synchronized (conjunto) {
                if (porCompeticion.get(competicionId) != conjunto) {
                    continue;
                }
                if (conjunto.size() >= maximo) {
                    throw new NegocioException(HttpStatus.SERVICE_UNAVAILABLE, CodigoError.DIRECTO_COMPLETO);
                }
                Suscripcion s = new Suscripcion(fabrica.apply(TIEMPO_MAXIMO_MS));
                conjunto.add(s);
                return s;
            }
        }
    }

    /** Se llama después del commit de la transacción que publicó el cambio (D33 de la 009). */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alCambiar(CambioCompeticion cambio) {
        Long id = cambio.competicionId();
        switch (cambio.tipo()) {
            case CAMBIO -> {
                if (!cambio.oculta()) {      // RF6: con la clasificación oculta no llega nada
                    avisar(id, TipoAviso.CLASIFICACION);
                }
            }
            case VISIBILIDAD -> avisar(id, TipoAviso.VISIBILIDAD);
            // D46: al publicar, un último aviso de visibilidad sin esperar y se cierra todo
            case PUBLICADA -> cerrarTodas(id, () -> SseEmitter.event().name("cambio")
                    .data("{\"tipos\":[" + TipoAviso.VISIBILIDAD.json() + "]}"));
            // al finalizar, el estado sin esperar (lo pendiente se descarta: el cliente relee todo) y se cierra
            case FINALIZADA -> cerrarTodas(id, () -> SseEmitter.event().name("estado")
                    .data("{\"estado\":\"FINALIZADA\"}"));
            // D60: la competición ya no existe; se corta el flujo sin avisar y el cliente relee y recibe 404
            case ELIMINADA -> cerrarTodas(id, null);
        }
    }

    /** Un comentario SSE (":") a cada suscripción cada 25 s; el cliente da el canal por caído a los 60 s (D50). */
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

    // --- agrupación ---

    private void avisar(Long competicionId, TipoAviso tipo) {
        Set<Suscripcion> destino = porCompeticion.get(competicionId);
        if (destino != null) {
            for (Suscripcion s : List.copyOf(destino)) {
                encolar(competicionId, s, tipo);
            }
        }
    }

    /**
     * Anota el tipo pendiente. Si no hay un envío ya en marcha, el aviso sale enseguida cuando
     * pasó más de un segundo desde el anterior y, si no, se programa para el final de ese segundo.
     * Los avisos que lleguen entremedias se suman a los pendientes y salen juntos.
     */
    private void encolar(Long competicionId, Suscripcion s, TipoAviso tipo) {
        boolean ahora = false;
        synchronized (s) {
            if (s.cerrada) {
                return;
            }
            s.pendientes.add(tipo);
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

    /** Envía los tipos acumulados en un solo "cambio". */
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
        try {
            s.emisor.send(SseEmitter.event().comment("latido"));
        } catch (IOException | RuntimeException e) {
            quitar(competicionId, s);
        }
    }

    // --- cierres ---

    /**
     * PUBLICADA, FINALIZADA y ELIMINADA: se saca el conjunto del mapa, se descarta lo pendiente, se
     * avisa (si hay evento) y se cierra.
     */
    private void cerrarTodas(Long competicionId, Supplier<SseEmitter.SseEventBuilder> evento) {
        Set<Suscripcion> todas = porCompeticion.remove(competicionId);
        if (todas == null) {
            return;
        }
        List<Suscripcion> copia;
        synchronized (todas) {          // espera a que acabe una apertura que ya tuviera el conjunto
            copia = List.copyOf(todas);
        }
        for (Suscripcion s : copia) {
            synchronized (s) {
                s.cerrada = true;
                s.pendientes.clear();
            }
            cancelar(s.envioProgramado);
            envios.execute(() -> {
                try {
                    if (evento != null) {
                        s.emisor.send(evento.get());
                    }
                } catch (IOException | RuntimeException e) {
                    // el navegador ya se había ido: solo queda cerrar
                } finally {
                    cancelar(s.cierre);
                    s.emisor.complete();
                }
            });
        }
    }

    /** Cierra una suscripción sin enviar nada más (fin del plazo de solo lectura). */
    private void cerrar(Long competicionId, Suscripcion s) {
        quitar(competicionId, s);
        s.emisor.complete();
    }

    /**
     * Retira la suscripción. Sin cerrojos de la suscripción a propósito: la llaman los avisos del
     * emisor, que pueden estar dentro de su propio cerrojo. Sí toma el del conjunto, el mismo que
     * usa {@link #registrar}, para que no se retire un conjunto en el que otro hilo está añadiendo.
     */
    private void quitar(Long competicionId, Suscripcion s) {
        s.cerrada = true;
        cancelar(s.cierre);
        cancelar(s.envioProgramado);
        Set<Suscripcion> conjunto = porCompeticion.get(competicionId);
        if (conjunto != null) {
            synchronized (conjunto) {
                conjunto.remove(s);
                if (conjunto.isEmpty()) {
                    porCompeticion.remove(competicionId, conjunto);
                }
            }
        }
    }

    private static void cancelar(ScheduledFuture<?> tarea) {
        if (tarea != null) {
            tarea.cancel(false);
        }
    }
}
