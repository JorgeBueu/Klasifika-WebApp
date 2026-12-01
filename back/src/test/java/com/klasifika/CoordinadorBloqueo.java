package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.klasifika.repository.CompeticionRepository;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mecánica de los tests de concurrencia con dos hilos reales contra PostgreSQL (extraída de
 * ConcurrenciaIT para que la usen también los de inscripción). Cómo se sincronizan, sin depender
 * de la suerte:
 * <ol>
 *   <li>El hilo A abre una transacción, bloquea la fila de la competición (SELECT ... FOR UPDATE,
 *       el mismo que usan todas las operaciones que escriben) y avisa con el latch {@code bloqueada}.</li>
 *   <li>Solo entonces el test lanza el hilo B con la operación a probar.</li>
 *   <li>El test espera, preguntando a PostgreSQL (pg_stat_activity), a que B figure como "esperando
 *       un bloqueo". Así sabemos que B está de verdad parado en la fila de A.</li>
 *   <li>Con B parado, el test suelta el latch {@code soltar}: A hace su cambio y confirma.</li>
 *   <li>B se despierta, ve lo que A dejó confirmado y se recoge su resultado.</li>
 * </ol>
 * No hay ningún sleep fijo: las esperas son por latch o por una condición (Awaitility).
 */
class CoordinadorBloqueo {

    static final long TIMEOUT_SEGUNDOS = 20;

    /** Cómo terminó el hilo B: con un valor o con una excepción (nunca las dos cosas). */
    record Resultado<T>(T valor, Throwable error) {
    }

    private final ExecutorService hilos;
    private final PlatformTransactionManager txManager;
    private final CompeticionRepository competiciones;
    private final JdbcTemplate jdbc;

    CoordinadorBloqueo(ExecutorService hilos, PlatformTransactionManager txManager,
                       CompeticionRepository competiciones, JdbcTemplate jdbc) {
        this.hilos = hilos;
        this.txManager = txManager;
        this.competiciones = competiciones;
        this.jdbc = jdbc;
    }

    /**
     * Ejecuta los pasos de la descripción de la clase sobre la competición {@code competicionId}.
     * {@code cambioDeA} se aplica dentro de la transacción de A, con la fila bloqueada, justo antes
     * de confirmar (si llama a un servicio {@code @Transactional}, este se une a esa transacción).
     */
    <T> Resultado<T> coordinar(long competicionId, Runnable cambioDeA, Callable<T> operacionB)
            throws Exception {
        return ejecutar(competicionId, cambioDeA, operacionB, false);
    }

    /**
     * Variante para choques con un índice único (por ejemplo, dos borradores renombrados a la vez
     * al mismo nombre): A bloquea la fila y aplica su cambio ANTES de lanzar B (el cambio tiene
     * que hacer saveAndFlush, para que el índice ya tenga la entrada sin confirmar) y espera sin
     * confirmar; B se lanza y queda parado en el índice, no en la fila; entonces A confirma.
     */
    <T> Resultado<T> coordinarTrasCambio(long competicionId, Runnable cambioDeA, Callable<T> operacionB)
            throws Exception {
        return ejecutar(competicionId, cambioDeA, operacionB, true);
    }

    private <T> Resultado<T> ejecutar(long competicionId, Runnable cambioDeA, Callable<T> operacionB,
                                      boolean cambioAntesDeLanzarB) throws Exception {
        CountDownLatch bloqueada = new CountDownLatch(1);
        CountDownLatch soltar = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(txManager);

        // Hilo A: transacción abierta con la fila bloqueada hasta el commit
        Future<?> a = hilos.submit(() -> tx.executeWithoutResult(estadoTx -> {
            competiciones.findParaModificarPorId(competicionId).orElseThrow();
            if (cambioAntesDeLanzarB) {
                cambioDeA.run();
            }
            bloqueada.countDown();
            esperar(soltar);
            if (!cambioAntesDeLanzarB) {
                cambioDeA.run();
            }
        }));
        assertThat(bloqueada.await(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)).as("A bloquea la fila").isTrue();

        // Hilo B: la operación a probar, capturando cómo termina
        Future<Resultado<T>> b = hilos.submit(() -> {
            try {
                return new Resultado<>(operacionB.call(), null);
            } catch (Throwable t) {
                return new Resultado<>(null, t);
            }
        });

        // B tiene que estar parado en el bloqueo de A, no terminado
        await().atMost(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS).until(this::hayUnaSesionEsperandoUnBloqueo);
        assertThat(b.isDone()).as("B sigue esperando mientras A tiene la fila").isFalse();

        soltar.countDown();
        a.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
        return b.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
    }

    private static void esperar(CountDownLatch latch) {
        try {
            if (!latch.await(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Tiempo agotado esperando la señal");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** PostgreSQL marca con wait_event_type = 'Lock' a las sesiones paradas en un bloqueo de fila. */
    private boolean hayUnaSesionEsperandoUnBloqueo() {
        Integer n = jdbc.queryForObject("select count(*) from pg_stat_activity "
                + "where datname = current_database() and wait_event_type = 'Lock'", Integer.class);
        return n != null && n > 0;
    }
}
