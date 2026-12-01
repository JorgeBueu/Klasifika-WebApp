package com.klasifika.directo;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.service.CambioCompeticion;
import com.klasifika.service.CambioCompeticion.Tipo;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Spec 009, T2 (RF15, D26, D31, D33): el canal sin Spring ni base de datos. En lugar de un navegador,
 * cada suscripción es un emisor de prueba que guarda lo que se le envía. Los envíos se hacen en el
 * mismo hilo (Runnable::run) para que los tests no dependan de los hilos virtuales; el cierre
 * programado sí usa un programador real, con vidas de unas décimas de segundo.
 */
class CanalDirectoTest {

    /** Un SseEmitter que, en vez de escribir en una respuesta HTTP, apunta lo que recibe. */
    static class EmisorPrueba extends SseEmitter {
        final List<String> enviado = new CopyOnWriteArrayList<>();
        volatile boolean completado;
        volatile boolean fallar;

        EmisorPrueba(Long timeout) {
            super(timeout);
        }

        @Override
        public void send(SseEventBuilder evento) throws IOException {
            if (fallar) {
                throw new IOException("el navegador se ha ido");
            }
            StringBuilder texto = new StringBuilder();
            evento.build().forEach(d -> texto.append(d.getData()));
            enviado.add(texto.toString());
        }

        @Override
        public void complete() {
            completado = true;
        }

        long contar(String evento) {
            return enviado.stream().filter(t -> t.contains("event:" + evento)).count();
        }
    }

    private final List<EmisorPrueba> emisores = new ArrayList<>();
    private ScheduledExecutorService programador;
    private CanalDirecto canal;

    @BeforeEach
    void preparar() {
        programador = Executors.newSingleThreadScheduledExecutor();
        canal = new CanalDirecto(Runnable::run, programador, timeout -> {
            EmisorPrueba e = new EmisorPrueba(timeout);
            emisores.add(e);
            return e;
        });
    }

    @AfterEach
    void cerrar() {
        programador.shutdownNow();
    }

    private EmisorPrueba abrir(long competicionId, Duration vida) {
        canal.abrir(competicionId, vida);
        return emisores.get(emisores.size() - 1);
    }

    private static void esperar(BooleanSupplier condicion) throws InterruptedException {
        long limite = System.currentTimeMillis() + 3000;
        while (!condicion.getAsBoolean() && System.currentTimeMillis() < limite) {
            Thread.sleep(10);
        }
    }

    @Test
    void abrirEnviaListoYCuentaUnSuscriptor() {
        EmisorPrueba e = abrir(7, Duration.ofHours(1));

        assertThat(e.enviado).hasSize(1);
        assertThat(e.enviado.get(0)).contains("event:listo");
        assertThat(canal.suscriptores(7)).isEqualTo(1);
        assertThat(canal.suscriptores(8)).isZero();
    }

    @Test
    void elTiempoMaximoDelEmisorEsLaVidaMasUnMargenDeSeguridad() {
        canal.abrir(7, Duration.ofSeconds(100));

        assertThat(emisores.get(0).getTimeout()).isEqualTo(130_000L);
    }

    @Test
    void unCambioLlegaSoloALasSuscripcionesDeEsaCompeticion() {
        EmisorPrueba de7a = abrir(7, Duration.ofHours(1));
        EmisorPrueba de7b = abrir(7, Duration.ofHours(1));
        EmisorPrueba de8 = abrir(8, Duration.ofHours(1));

        canal.alCambiar(new CambioCompeticion(7L, null, false, Tipo.CAMBIO));

        assertThat(de7a.contar("cambio")).isEqualTo(1);
        assertThat(de7b.contar("cambio")).isEqualTo(1);
        assertThat(de8.contar("cambio")).isZero();
        // el aviso no lleva datos de la competición
        assertThat(de7a.enviado.get(1)).contains("data:{\"tipo\":\"cambio\"}");
        assertThat(canal.suscriptores(7)).isEqualTo(2);
    }

    @Test
    void laVisibilidadYLaPublicacionNoLleganAlOrganizador() {
        EmisorPrueba e = abrir(7, Duration.ofHours(1));

        canal.alCambiar(new CambioCompeticion(7L, null, true, Tipo.VISIBILIDAD));
        canal.alCambiar(new CambioCompeticion(7L, null, false, Tipo.PUBLICADA));

        assertThat(e.enviado).hasSize(1);   // solo el "listo"
        assertThat(e.completado).isFalse();
        assertThat(canal.suscriptores(7)).isEqualTo(1);
    }

    @Test
    void laCompeticionEliminadaNoHaceNadaEnElCanalDelOrganizador() {
        EmisorPrueba e = abrir(7, Duration.ofHours(1));

        canal.alCambiar(new CambioCompeticion(7L, null, false, Tipo.ELIMINADA));

        assertThat(e.enviado).hasSize(1);   // solo el "listo": spec 011, ELIMINADA es solo del canal público
        assertThat(e.completado).isFalse();
        assertThat(canal.suscriptores(7)).isEqualTo(1);
    }

    @Test
    void finalizadaEnviaEstadoCierraTodasLasDeEsaCompeticionYDejaCero() {
        EmisorPrueba de7a = abrir(7, Duration.ofHours(1));
        EmisorPrueba de7b = abrir(7, Duration.ofHours(1));
        EmisorPrueba de8 = abrir(8, Duration.ofHours(1));

        canal.alCambiar(new CambioCompeticion(7L, null, false, Tipo.FINALIZADA));

        for (EmisorPrueba e : List.of(de7a, de7b)) {
            assertThat(e.enviado.get(e.enviado.size() - 1)).contains("event:estado")
                    .contains("data:{\"estado\":\"FINALIZADA\"}");
            assertThat(e.completado).isTrue();
        }
        assertThat(canal.suscriptores(7)).isZero();
        // otra competición: ni aviso ni cierre
        assertThat(de8.contar("estado")).isZero();
        assertThat(de8.completado).isFalse();
        assertThat(canal.suscriptores(8)).isEqualTo(1);
    }

    @Test
    void unEnvioConErrorQuitaLaSuscripcionYLasDemasSiguen() {
        EmisorPrueba caida = abrir(7, Duration.ofHours(1));
        EmisorPrueba viva = abrir(7, Duration.ofHours(1));
        caida.fallar = true;

        canal.alCambiar(new CambioCompeticion(7L, null, false, Tipo.CAMBIO));

        assertThat(canal.suscriptores(7)).isEqualTo(1);
        assertThat(viva.contar("cambio")).isEqualTo(1);
        assertThat(caida.contar("cambio")).isZero();
    }

    @Test
    void elCierreProgramadoLlegaCuandoSeAcabaLaVida() throws Exception {
        EmisorPrueba corta = abrir(7, Duration.ofMillis(100));
        EmisorPrueba larga = abrir(7, Duration.ofHours(1));

        esperar(() -> corta.completado);

        assertThat(corta.completado).isTrue();
        assertThat(larga.completado).isFalse();
        assertThat(canal.suscriptores(7)).isEqualTo(1);
    }

    @Test
    void unaVidaYaVencidaCierraEnseguida() throws Exception {
        EmisorPrueba e = abrir(7, Duration.ofSeconds(-5));

        esperar(() -> e.completado);

        assertThat(e.completado).isTrue();
        assertThat(canal.suscriptores(7)).isZero();
    }

    @Test
    void elLatidoLlegaATodasLasSuscripcionesDeTodasLasCompeticiones() {
        EmisorPrueba de7 = abrir(7, Duration.ofHours(1));
        EmisorPrueba de8 = abrir(8, Duration.ofHours(1));

        canal.latido();

        for (EmisorPrueba e : List.of(de7, de8)) {
            assertThat(e.enviado).hasSize(2);
            // un comentario SSE empieza por ":" y no es un evento
            assertThat(e.enviado.get(1)).startsWith(":").doesNotContain("event:");
        }
    }

    @Test
    void unLatidoConErrorQuitaLaSuscripcion() {
        EmisorPrueba e = abrir(7, Duration.ofHours(1));
        e.fallar = true;

        canal.latido();

        assertThat(canal.suscriptores(7)).isZero();
    }
}
