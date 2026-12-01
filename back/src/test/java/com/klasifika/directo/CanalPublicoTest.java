package com.klasifika.directo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.klasifika.directo.CanalDirectoTest.EmisorPrueba;
import com.klasifika.directo.CanalParticipanteTest.ProgramadorManual;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.service.CambioCompeticion;
import com.klasifika.service.CambioCompeticion.Tipo;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Spec 011, T2 (RF6, RF7, RF31; D46, D50, D55, D60): el canal público sin Spring ni base de datos.
 * Mismo montaje que CanalParticipanteTest: envios sincronos, reloj numerico y programador manual.
 * El maximo por competicion es 2 para poder probarlo sin abrir 500 conexiones.
 */
class CanalPublicoTest {

    private static final long COMP = 7;

    private final List<EmisorPrueba> emisores = new ArrayList<>();
    private ProgramadorManual programador;
    private long ahora;
    private CanalPublico canal;

    @BeforeEach
    void preparar() {
        ahora = 10_000;
        programador = new ProgramadorManual();
        canal = new CanalPublico(Runnable::run, programador, timeout -> {
            EmisorPrueba e = new EmisorPrueba(timeout);
            emisores.add(e);
            return e;
        }, () -> ahora, 2);
    }

    @AfterEach
    void cerrar() {
        programador.shutdownNow();
    }

    private EmisorPrueba abrir(long competicionId, Instant fin) {
        canal.abrir(competicionId, fin);
        return emisores.get(emisores.size() - 1);
    }

    private EmisorPrueba abrir(long competicionId) {
        return abrir(competicionId, null);
    }

    private static CambioCompeticion cambio(long competicionId, boolean oculta) {
        return new CambioCompeticion(competicionId, 11L, oculta, Tipo.CAMBIO);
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
        EmisorPrueba e = abrir(COMP);

        assertThat(e.enviado).hasSize(1);
        assertThat(e.enviado.get(0)).contains("event:listo").contains("data:{}");
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
        assertThat(canal.suscriptores(8)).isZero();
        assertThat(e.getTimeout()).isEqualTo(3_600_000L);
    }

    // --- tipos (RF6) ---

    @Test
    void unCambioVisibleAvisaDeLaClasificacionYOcultoNoEnviaNada() {
        EmisorPrueba e = abrir(COMP);

        canal.alCambiar(cambio(COMP, false));
        assertThat(ultimo(e)).contains("event:cambio").contains("data:{\"tipos\":[\"clasificacion\"]}");

        EmisorPrueba otra = abrir(8);
        canal.alCambiar(cambio(8, true));
        assertThat(otra.enviado).hasSize(1);          // solo el "listo"
        assertThat(programador.vivas()).isEmpty();
    }

    @Test
    void laVisibilidadLlegaComoVisibilidadYLaSuscripcionSigueAbierta() {
        EmisorPrueba e = abrir(COMP);

        canal.alCambiar(de(COMP, Tipo.VISIBILIDAD, true));

        assertThat(ultimo(e)).contains("data:{\"tipos\":[\"visibilidad\"]}");
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
    }

    // --- agrupacion (RF33 de la 010) ---

    @Test
    void elPrimerAvisoSaleEnseguidaYLosSiguientesDelMismoSegundoSeJuntan() {
        EmisorPrueba e = abrir(COMP);

        canal.alCambiar(cambio(COMP, false));               // sale ya
        assertThat(e.contar("cambio")).isEqualTo(1);
        assertThat(programador.vivas()).isEmpty();

        ahora = 10_300;
        canal.alCambiar(cambio(COMP, false));               // retenido
        ahora = 10_400;
        canal.alCambiar(de(COMP, Tipo.VISIBILIDAD, false)); // se suma, sin programar otro envio
        assertThat(e.contar("cambio")).isEqualTo(1);
        assertThat(programador.vivas()).hasSize(1);
        assertThat(programador.vivas().get(0).retardoMs()).isEqualTo(700);   // 10_000 + 1000 - 10_300

        ahora = 11_000;
        programador.ejecutar(programador.vivas().get(0));
        assertThat(e.contar("cambio")).isEqualTo(2);
        assertThat(ultimo(e)).contains("data:{\"tipos\":[\"clasificacion\",\"visibilidad\"]}");
    }

    @Test
    void despuesDeUnSegundoSinAvisosElSiguienteVuelveASalirEnseguida() {
        EmisorPrueba e = abrir(COMP);
        canal.alCambiar(cambio(COMP, false));

        ahora = 12_500;
        canal.alCambiar(cambio(COMP, false));

        assertThat(e.contar("cambio")).isEqualTo(2);
        assertThat(programador.tareas).isEmpty();
    }

    // --- publicar, finalizar y eliminar (D46, D60) ---

    @Test
    void publicarAvisaDeLaVisibilidadSinEsperarCierraYDejaCero() {
        EmisorPrueba a = abrir(COMP);
        EmisorPrueba b = abrir(COMP);
        EmisorPrueba otra = abrir(8);
        canal.alCambiar(cambio(COMP, false));
        ahora = 10_100;
        canal.alCambiar(cambio(COMP, false));               // retenido
        long antes = a.enviado.size();

        canal.alCambiar(de(COMP, Tipo.PUBLICADA, false));

        for (EmisorPrueba e : List.of(a, b)) {
            assertThat(ultimo(e)).contains("event:cambio").contains("data:{\"tipos\":[\"visibilidad\"]}");
            assertThat(e.completado).isTrue();
        }
        assertThat(a.enviado).hasSize((int) antes + 1);     // lo retenido se descarta
        assertThat(canal.suscriptores(COMP)).isZero();
        assertThat(programador.vivas()).isEmpty();
        assertThat(otra.completado).isFalse();
        assertThat(canal.suscriptores(8)).isEqualTo(1);
    }

    @Test
    void finalizarEnviaEstadoCierraYDescartaLoPendiente() {
        EmisorPrueba e = abrir(COMP);
        canal.alCambiar(cambio(COMP, false));
        ahora = 10_100;
        canal.alCambiar(cambio(COMP, false));               // retenido
        long antes = e.enviado.size();

        canal.alCambiar(de(COMP, Tipo.FINALIZADA, false));

        assertThat(e.enviado).hasSize((int) antes + 1);
        assertThat(ultimo(e)).contains("event:estado").contains("data:{\"estado\":\"FINALIZADA\"}");
        assertThat(e.completado).isTrue();
        assertThat(canal.suscriptores(COMP)).isZero();
        assertThat(programador.vivas()).isEmpty();
    }

    @Test
    void eliminarCierraTodasSinEnviarNadaYSoloLasDeEsaCompeticion() {
        EmisorPrueba a = abrir(COMP);
        EmisorPrueba b = abrir(COMP);
        EmisorPrueba otra = abrir(8);

        canal.alCambiar(de(COMP, Tipo.ELIMINADA, false));

        for (EmisorPrueba e : List.of(a, b)) {
            assertThat(e.enviado).hasSize(1);               // solo el "listo"
            assertThat(e.completado).isTrue();
        }
        assertThat(canal.suscriptores(COMP)).isZero();
        assertThat(otra.completado).isFalse();
        assertThat(canal.suscriptores(8)).isEqualTo(1);
    }

    @Test
    void eliminarSinSuscriptoresNoHaceNada() {
        canal.alCambiar(de(COMP, Tipo.ELIMINADA, false));

        assertThat(canal.suscriptores(COMP)).isZero();
    }

    // --- latido (D50) ---

    @Test
    void elLatidoEnviaUnComentarioATodas() {
        EmisorPrueba a = abrir(COMP);
        EmisorPrueba b = abrir(8);

        canal.latido();

        assertThat(a.enviado).hasSize(2);
        assertThat(ultimo(a)).startsWith(":").doesNotContain("event:");
        assertThat(ultimo(b)).startsWith(":");
    }

    @Test
    void unLatidoConErrorQuitaLaSuscripcion() {
        EmisorPrueba e = abrir(COMP);
        e.fallar = true;

        canal.latido();

        assertThat(canal.suscriptores(COMP)).isZero();
    }

    // --- cierre por fin del plazo (RF6) ---

    @Test
    void conUnFinProgramaElCierreYSinFinNo() {
        EmisorPrueba sinFin = abrir(COMP, null);
        assertThat(programador.tareas).isEmpty();

        EmisorPrueba conFin = abrir(COMP, Instant.ofEpochMilli(ahora + 5_000));

        assertThat(programador.vivas()).hasSize(1);
        assertThat(programador.vivas().get(0).retardoMs()).isEqualTo(5_000);
        ahora += 5_000;
        programador.ejecutar(programador.vivas().get(0));
        assertThat(conFin.completado).isTrue();
        assertThat(sinFin.completado).isFalse();
        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
    }

    // --- maximo por competicion (RF31, D55) ---

    @Test
    void elTerceroRecibeDirectoCompletoSinTocarLosDosAbiertosYAlCerrarseUnoVuelveAHaberHueco() {
        EmisorPrueba a = abrir(COMP, Instant.ofEpochMilli(ahora + 5_000));
        EmisorPrueba b = abrir(COMP);

        assertThatThrownBy(() -> canal.abrir(COMP, null))
                .isInstanceOfSatisfying(NegocioException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(e.getCodigos()).containsExactly(CodigoError.DIRECTO_COMPLETO);
                });
        assertThat(emisores).hasSize(2);                    // ni se creo el emisor
        assertThat(canal.suscriptores(COMP)).isEqualTo(2);
        assertThat(a.completado).isFalse();
        assertThat(b.completado).isFalse();

        ahora += 5_000;
        programador.ejecutar(programador.vivas().get(0));   // la primera llega a su fin y se cierra
        assertThat(a.completado).isTrue();
        EmisorPrueba c = abrir(COMP);
        assertThat(canal.suscriptores(COMP)).isEqualTo(2);
        assertThat(c.enviado.get(0)).contains("event:listo");
    }

    @Test
    void elMaximoEsPorCompeticion() {
        abrir(COMP);
        abrir(COMP);

        abrir(8);

        assertThat(canal.suscriptores(8)).isEqualTo(1);
    }

    // --- errores ---

    @Test
    void unEnvioConErrorQuitaLaSuscripcionYLasDemasSiguen() {
        EmisorPrueba caida = abrir(COMP);
        EmisorPrueba viva = abrir(COMP);
        caida.fallar = true;

        canal.alCambiar(cambio(COMP, false));

        assertThat(canal.suscriptores(COMP)).isEqualTo(1);
        assertThat(viva.contar("cambio")).isEqualTo(1);
    }
}
