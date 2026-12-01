package com.klasifika.directo;

import com.klasifika.service.CambioCompeticion;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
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
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Canal en directo (Server-Sent Events) de la clasificación para el organizador (spec 009, RF15, T-6).
 * Guarda las suscripciones por competición. Quien llama a {@link #abrir} ya comprobó que la
 * competición es de la organización del token, así que los avisos, que se reparten por id de
 * competición, nunca llegan a otra organización. Los avisos no llevan datos: el cliente vuelve a
 * leer la clasificación con la API normal, que comprueba todos los permisos otra vez.
 */
@Component
public class CanalDirecto {

    /** Margen sobre la vida del token para el tiempo máximo del emisor (red de seguridad). */
    private static final Duration MARGEN = Duration.ofSeconds(30);

    /** Una conexión abierta: su emisor y la tarea que la cerrará al caducar el token. */
    private static final class Suscripcion {
        final SseEmitter emisor;
        volatile ScheduledFuture<?> cierre;

        Suscripcion(SseEmitter emisor) {
            this.emisor = emisor;
        }
    }

    private final Map<Long, Set<Suscripcion>> porCompeticion = new ConcurrentHashMap<>();
    private final Executor envios;
    private final ScheduledExecutorService programador;
    private final LongFunction<SseEmitter> fabrica;

    public CanalDirecto() {
        this(Executors.newVirtualThreadPerTaskExecutor(),
                Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread hilo = new Thread(r, "canal-directo-cierres");
                    hilo.setDaemon(true);
                    return hilo;
                }),
                SseEmitter::new);
    }

    /** Constructor para los tests: ejecutores y fábrica de emisores a medida. */
    CanalDirecto(Executor envios, ScheduledExecutorService programador, LongFunction<SseEmitter> fabrica) {
        this.envios = envios;
        this.programador = programador;
        this.fabrica = fabrica;
    }

    /**
     * Registra una suscripción, le manda "listo" y programa su cierre para cuando caduque el token
     * ({@code vida}, D26). El "listo" que se envía antes de que Spring conecte el emisor con la
     * respuesta queda guardado y sale en cuanto se conecta.
     */
    public SseEmitter abrir(long competicionId, Duration vida) {
        SseEmitter emisor = fabrica.apply(vida.plus(MARGEN).toMillis());
        Suscripcion s = new Suscripcion(emisor);
        porCompeticion.computeIfAbsent(competicionId, k -> ConcurrentHashMap.newKeySet()).add(s);
        emisor.onCompletion(() -> quitar(competicionId, s));
        emisor.onError(e -> quitar(competicionId, s));
        emisor.onTimeout(() -> {
            quitar(competicionId, s);
            emisor.complete();
        });
        s.cierre = programador.schedule(() -> {
            quitar(competicionId, s);
            emisor.complete();
        }, Math.max(0, vida.toMillis()), TimeUnit.MILLISECONDS);
        enviar(competicionId, s, SseEmitter.event().name("listo").data("{}"), false);
        return emisor;
    }

    /** D33: se llama después del commit de la transacción que publicó el cambio. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alCambiar(CambioCompeticion cambio) {
        Long id = cambio.competicionId();
        if (cambio.tipo() == CambioCompeticion.Tipo.VISIBILIDAD || cambio.tipo() == CambioCompeticion.Tipo.PUBLICADA
                || cambio.tipo() == CambioCompeticion.Tipo.ELIMINADA) {
            return;   // spec 010 (D10): al organizador no le cambia nada, es quien lo hace; ELIMINADA (011) no es suya
        }
        if (cambio.tipo() == CambioCompeticion.Tipo.FINALIZADA) {
            // D31: se saca el conjunto del mapa (0 suscriptores) y a cada una se le avisa y se cierra
            Set<Suscripcion> todas = porCompeticion.remove(id);
            if (todas != null) {
                for (Suscripcion s : List.copyOf(todas)) {
                    enviar(id, s, SseEmitter.event().name("estado").data("{\"estado\":\"FINALIZADA\"}"), true);
                }
            }
            return;
        }
        Set<Suscripcion> destino = porCompeticion.get(id);
        if (destino != null) {
            for (Suscripcion s : List.copyOf(destino)) {
                enviar(id, s, SseEmitter.event().name("cambio").data("{\"tipo\":\"cambio\"}"), false);
            }
        }
    }

    /** Un comentario SSE (":") a todos cada 25 s: mantiene viva la conexión y detecta los caídos. */
    @Scheduled(fixedRate = 25_000)
    public void latido() {
        porCompeticion.forEach((id, suscripciones) -> {
            for (Suscripcion s : List.copyOf(suscripciones)) {
                enviar(id, s, SseEmitter.event().comment("latido"), false);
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

    /**
     * Envía en otro hilo, para que un navegador lento no retrase a quien registró el resultado. Si
     * falla (el navegador se cerró, o el emisor ya estaba completado), se quita la suscripción.
     */
    private void enviar(Long competicionId, Suscripcion s, SseEmitter.SseEventBuilder evento, boolean cerrar) {
        envios.execute(() -> {
            try {
                s.emisor.send(evento);
                if (cerrar) {
                    cancelarCierre(s);
                    s.emisor.complete();
                }
            } catch (Exception e) {
                quitar(competicionId, s);
            }
        });
    }

    private void quitar(Long competicionId, Suscripcion s) {
        cancelarCierre(s);
        porCompeticion.computeIfPresent(competicionId, (k, conjunto) -> {
            conjunto.remove(s);
            return conjunto.isEmpty() ? null : conjunto;
        });
    }

    private static void cancelarCierre(Suscripcion s) {
        ScheduledFuture<?> tarea = s.cierre;
        if (tarea != null) {
            tarea.cancel(false);
        }
    }
}
