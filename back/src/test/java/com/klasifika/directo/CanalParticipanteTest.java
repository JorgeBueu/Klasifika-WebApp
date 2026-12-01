package com.klasifika.directo;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.directo.CanalDirectoTest.EmisorPrueba;
import com.klasifika.service.CambioCompeticion;
import com.klasifika.service.CambioCompeticion.Tipo;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Spec 010, T2 (RF13, RF14, RF23, RF30, RF33; D46, D51, D58, D66, D67): el canal del participante sin
 * Spring ni base de datos. Los envíos son síncronos (Runnable::run), el reloj es un número que mueve
 * el test y el programador es manual: las tareas se guardan y es el test quien las ejecuta, así
 * "pasa un segundo" no necesita ningún sleep.
 */
class CanalParticipanteTest {

    /** Programador que no ejecuta nada solo: guarda cada tarea con su retardo para que el test la lance. */
    static class ProgramadorManual extends ScheduledThreadPoolExecutor {
        record Tarea(Runnable accion, long retardoMs, ScheduledFuture<?> futuro) {}

        final List<Tarea> tareas = new ArrayList<>();

        ProgramadorManual() {
            super(1);
        }

        @Override
        public ScheduledFuture<?> schedule(Runnable accion, long retardo, TimeUnit unidad) {
            // un futuro de verdad (a un día) para que cancel() funcione; la acción real la lanza el test
            ScheduledFuture<?> futuro = super.schedule(() -> { }, 1, TimeUnit.DAYS);
            tareas.add(new Tarea(accion, unidad.toMillis(retardo), futuro));
            return futuro;
        }

        List<Tarea> vivas() {
            return tareas.stream().filter(t -> !t.futuro().isCancelled()).toList();
        }

        void ejecutar(Tarea t) {
            if (!t.futuro().isCancelled()) {
                t.accion().run();
            }
        }
    }

    private static final long COMP = 7;
    private static final long EQUIPO_A = 11;
    private static final long EQUIPO_B = 12;

    private final List<EmisorPrueba> emisores = new ArrayList<>();
    private final Set<String> sesionesCaidas = new HashSet<>();
    private ProgramadorManual programador;
    private long ahora;
    private CanalParticipante canal;

    @BeforeEach
    void preparar() {
        ahora = 10_000;
        programador = new ProgramadorManual();
        canal = new CanalParticipante(Runnable::run, programador, timeout -> {
            EmisorPrueba e = new EmisorPrueba(timeout);
            emisores.add(e);
            return e;
        }, () -> ahora, resumen -> !sesionesCaidas.contains(resumen));
    }

    @AfterEach
    void cerrar() {
        programador.shutdownNow();
    }

    private EmisorPrueba abrir(long competicionId, long participanteId, long equipoId, Instant fin) {
        canal.abrir(competicionId, participanteId, equipoId, "sesion-" + participanteId, fin);
        return emisores.get(emisores.size() - 1);
    }

    private EmisorPrueba abrir(long competicionId, long equipoId) {
        return abrir(competicionId, equipoId * 100, equipoId, null);
    }

    private static CambioCompeticion cambio(long competicionId, long equipoId, boolean oculta) {
        return new CambioCompeticion(competicionId, equipoId, oculta, Tipo.CAMBIO);
    }

    private static CambioCompeticion de(long competicionId, Tipo tipo, boolean oculta) {
        return new CambioCompeticion(competicionId, null, oculta, tipo);
    }

    private static String ultimo(EmisorPrueba e) {
        return e.enviado.get(e.enviado.size() - 1);
    }

    // --- apertura ---

    @Test
    void abrirEnviaListoCuentaUnSuscriptorYPoneUnaHoraDeTiempoMaximo() {
        EmisorPrueba e = abrir(COMP, EQUIPO_A);

        assertThat(e.enviado).hasSize(1);
        assertThat(e.enviado.get(0)).contains("event:listo").contains("data:{}");
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
        assertThat(canal.suscriptores(8)).isZero();
        assertThat(e.getTimeout()).isEqualTo(3_600_000L);
    }

    // --- tipos por suscripción (RF13, D51) ---

    @Test
    void unCambioDelPropioEquipoLlevaEquipoYCompeticionYElDeOtroSoloCompeticion() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);
        EmisorPrueba delB = abrir(COMP, EQUIPO_B);

        canal.alCambiar(cambio(COMP, EQUIPO_A, false));

        assertThat(ultimo(delA)).contains("event:cambio").contains("data:{\"tipos\":[\"equipo\",\"competicion\"]}");
        assertThat(ultimo(delB)).contains("event:cambio").contains("data:{\"tipos\":[\"competicion\"]}");
    }

    @Test
    void conLaClasificacionOcultaElCambioDeOtroEquipoNoLlegaPeroElPropioSi() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);
        EmisorPrueba delB = abrir(COMP, EQUIPO_B);

        canal.alCambiar(cambio(COMP, EQUIPO_A, true));

        assertThat(ultimo(delA)).contains("data:{\"tipos\":[\"equipo\",\"competicion\"]}");
        assertThat(delB.enviado).hasSize(1);   // solo el "listo"
        assertThat(programador.vivas()).isEmpty();
    }

    @Test
    void laVisibilidadLlegaATodosComoVisibilidad() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);
        EmisorPrueba delB = abrir(COMP, EQUIPO_B);

        canal.alCambiar(de(COMP, Tipo.VISIBILIDAD, true));

        assertThat(ultimo(delA)).contains("data:{\"tipos\":[\"visibilidad\"]}");
        assertThat(ultimo(delB)).contains("data:{\"tipos\":[\"visibilidad\"]}");
        assertThat(canal.suscriptores(COMP)).isEqualTo(2);
    }

    // --- agrupación (RF33, D67) ---

    @Test
    void elPrimerAvisoSaleEnseguidaYLosSiguientesDelMismoSegundoSeJuntan() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);

        canal.alCambiar(cambio(COMP, EQUIPO_B, false));      // sale ya: solo "competicion"
        assertThat(delA.contar("cambio")).isEqualTo(1);
        assertThat(ultimo(delA)).contains("data:{\"tipos\":[\"competicion\"]}");
        assertThat(programador.vivas()).isEmpty();

        ahora = 10_300;
        canal.alCambiar(cambio(COMP, EQUIPO_B, false));      // dentro del segundo: se retiene
        ahora = 10_400;
        canal.alCambiar(cambio(COMP, EQUIPO_A, false));      // idem, y no programa otro envío
        assertThat(delA.contar("cambio")).isEqualTo(1);
        assertThat(programador.vivas()).hasSize(1);
        assertThat(programador.vivas().get(0).retardoMs()).isEqualTo(700);   // 10_000 + 1000 - 10_300

        ahora = 11_000;
        programador.ejecutar(programador.vivas().get(0));    // se cumple el segundo
        assertThat(delA.contar("cambio")).isEqualTo(2);
        assertThat(ultimo(delA)).contains("data:{\"tipos\":[\"equipo\",\"competicion\"]}");
        assertThat(programador.vivas()).hasSize(1);          // la tarea ya ejecutada sigue en la lista, no se repite
    }

    @Test
    void despuesDeUnSegundoSinAvisosElSiguienteVuelveASalirEnseguida() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);
        canal.alCambiar(cambio(COMP, EQUIPO_A, false));

        ahora = 12_500;
        canal.alCambiar(cambio(COMP, EQUIPO_A, false));

        assertThat(delA.contar("cambio")).isEqualTo(2);
        assertThat(programador.tareas).isEmpty();
    }

    // --- publicar y finalizar (D66, D58) ---

    @Test
    void publicarAvisaDeLaVisibilidadSinEsperarCierraYDejaCero() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);
        EmisorPrueba delB = abrir(COMP, EQUIPO_B);
        EmisorPrueba otra = abrir(8, EQUIPO_A);
        canal.alCambiar(cambio(COMP, EQUIPO_A, true));       // sale ya
        ahora = 10_100;
        canal.alCambiar(cambio(COMP, EQUIPO_A, true));       // queda retenido
        long antes = delA.enviado.size();

        canal.alCambiar(de(COMP, Tipo.PUBLICADA, false));

        for (EmisorPrueba e : List.of(delA, delB)) {
            assertThat(ultimo(e)).contains("event:cambio").contains("data:{\"tipos\":[\"visibilidad\"]}");
            assertThat(e.completado).isTrue();
        }
        assertThat(delA.enviado).hasSize((int) antes + 1);   // lo retenido se descarta
        assertThat(canal.suscriptores(COMP)).isZero();
        assertThat(programador.vivas()).isEmpty();           // el envío retenido se canceló
        assertThat(otra.completado).isFalse();
        assertThat(canal.suscriptores(8)).isEqualTo(1);
    }

    @Test
    void finalizarEnviaEstadoCierraYDescartaLoPendiente() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);
        canal.alCambiar(cambio(COMP, EQUIPO_A, false));
        ahora = 10_100;
        canal.alCambiar(cambio(COMP, EQUIPO_A, false));      // retenido
        long antes = delA.enviado.size();

        canal.alCambiar(de(COMP, Tipo.FINALIZADA, false));

        assertThat(delA.enviado).hasSize((int) antes + 1);
        assertThat(ultimo(delA)).contains("event:estado").contains("data:{\"estado\":\"FINALIZADA\"}");
        assertThat(delA.completado).isTrue();
        assertThat(canal.suscriptores(COMP)).isZero();
        assertThat(programador.vivas()).isEmpty();
    }

    @Test
    void laCompeticionEliminadaNoHaceNadaEnElCanalDelParticipante() {
        EmisorPrueba delA = abrir(COMP, EQUIPO_A);

        canal.alCambiar(de(COMP, Tipo.ELIMINADA, false));

        assertThat(delA.enviado).hasSize(1);   // solo el "listo": spec 011, ELIMINADA es solo del canal público
        assertThat(delA.completado).isFalse();
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
    }

    // --- sesión vigente (RF14) ---

    @Test
    void conLaSesionCaidaElSiguienteAvisoCierraSinEnviarNada() {
        EmisorPrueba e = abrir(COMP, EQUIPO_A);
        sesionesCaidas.add("sesion-" + EQUIPO_A * 100);

        canal.alCambiar(cambio(COMP, EQUIPO_A, false));

        assertThat(e.enviado).hasSize(1);   // solo el "listo"
        assertThat(e.completado).isTrue();
        assertThat(canal.suscriptores(COMP)).isZero();
    }

    @Test
    void elLatidoEnviaUnComentarioSiLaSesionValeYCierraSiNo() {
        EmisorPrueba vive = abrir(COMP, 1, EQUIPO_A, null);
        EmisorPrueba cae = abrir(COMP, 2, EQUIPO_B, null);
        sesionesCaidas.add("sesion-2");

        canal.latido();

        assertThat(vive.enviado).hasSize(2);
        assertThat(ultimo(vive)).startsWith(":").doesNotContain("event:");
        assertThat(vive.completado).isFalse();
        assertThat(cae.enviado).hasSize(1);
        assertThat(cae.completado).isTrue();
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
    }

    // --- cierre por fin del plazo (RF14) ---

    @Test
    void conUnFinProgramaElCierreYSinFinNo() {
        EmisorPrueba sinFin = abrir(COMP, 1, EQUIPO_A, null);
        assertThat(programador.tareas).isEmpty();

        EmisorPrueba conFin = abrir(COMP, 2, EQUIPO_B, Instant.ofEpochMilli(ahora + 5_000));

        assertThat(programador.vivas()).hasSize(1);
        assertThat(programador.vivas().get(0).retardoMs()).isEqualTo(5_000);
        ahora += 5_000;
        programador.ejecutar(programador.vivas().get(0));
        assertThat(conFin.completado).isTrue();
        assertThat(sinFin.completado).isFalse();
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
    }

    // --- aislamiento y errores ---

    @Test
    void losAvisosSoloLlegantALaCompeticionDelCambio() {
        EmisorPrueba de7 = abrir(7, EQUIPO_A);
        EmisorPrueba de8 = abrir(8, EQUIPO_A);

        canal.alCambiar(cambio(7, EQUIPO_A, false));
        canal.alCambiar(de(7, Tipo.FINALIZADA, false));

        assertThat(de7.contar("cambio")).isEqualTo(1);
        assertThat(de8.enviado).hasSize(1);
        assertThat(de8.completado).isFalse();
    }

    @Test
    void unEnvioConErrorQuitaLaSuscripcionYLasDemasSiguen() {
        EmisorPrueba caida = abrir(COMP, 1, EQUIPO_A, null);
        EmisorPrueba viva = abrir(COMP, 2, EQUIPO_A, null);
        caida.fallar = true;

        canal.alCambiar(cambio(COMP, EQUIPO_A, false));

        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
        assertThat(viva.contar("cambio")).isEqualTo(1);
    }

    @Test
    void unLatidoConErrorQuitaLaSuscripcion() {
        EmisorPrueba e = abrir(COMP, EQUIPO_A);
        e.fallar = true;

        canal.latido();

        assertThat(canal.suscriptores(COMP)).isZero();
    }
}
