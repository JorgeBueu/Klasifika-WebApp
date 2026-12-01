package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.entity.EstadoCompeticion;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * Spec 012, B1 (RF1, RF2, RF11, RF13, RF19; D3, D15, D20, D27, D31, D33, D43): los plazos del
 * borrado, con instantes fijos y sin Spring ni base de datos. San Granito finalizado el 12/06/2027
 * a las 21:00 en Madrid (19:00Z): el cierre es el 28/06 a las 00:00 de Madrid (27/06 22:00Z).
 */
class PlazoBorradoTest {

    private static final Instant FIN = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");
    private static final EstadoCompeticion FINALIZADA = EstadoCompeticion.FINALIZADA;

    // --- toca ---

    @Test
    void antesDelCierreNoTocaYEnElCierreSi() {
        assertThat(PlazoBorrado.toca(FINALIZADA, FIN, null, Instant.parse("2027-06-27T21:59:59Z"))).isFalse();
        assertThat(PlazoBorrado.toca(FINALIZADA, FIN, null, CIERRE)).isTrue();
        assertThat(PlazoBorrado.toca(FINALIZADA, FIN, null, CIERRE.plusSeconds(1))).isTrue();
    }

    @Test
    void sinFechaFinTocaSiempre() {
        assertThat(PlazoBorrado.toca(FINALIZADA, null, null, Instant.parse("2027-06-12T19:00:00Z"))).isTrue();
    }

    @Test
    void yaBorradaNoToca() {
        assertThat(PlazoBorrado.toca(FINALIZADA, FIN, CIERRE, CIERRE.plusSeconds(60))).isFalse();
        assertThat(PlazoBorrado.toca(FINALIZADA, null, CIERRE, CIERRE.plusSeconds(60))).isFalse();
    }

    @Test
    void soloLasFinalizadasTocan() {
        for (EstadoCompeticion estado : EstadoCompeticion.values()) {
            if (estado != FINALIZADA) {
                assertThat(PlazoBorrado.toca(estado, FIN, null, CIERRE.plusSeconds(60))).isFalse();
                assertThat(PlazoBorrado.toca(estado, null, null, CIERRE.plusSeconds(60))).isFalse();
            }
        }
    }

    @Test
    void finalizadaEntreLas0000YLas0200LocalesCuentaDesdeElDiaLocal() {
        // 13/06/2027 00:30 en Madrid = 12/06 22:30Z: el día local es el 13, el cierre el 29/06 00:00
        Instant fin = Instant.parse("2027-06-12T22:30:00Z");
        Instant cierre = Instant.parse("2027-06-28T22:00:00Z");
        assertThat(PlazoBorrado.toca(FINALIZADA, fin, null, cierre.minusSeconds(1))).isFalse();
        assertThat(PlazoBorrado.toca(FINALIZADA, fin, null, cierre)).isTrue();
    }

    @Test
    void conElCambioDeHoraElCierreSeCalculaEnMadrid() {
        // finalizada el 20/10/2027: cierre el 05/11 a las 00:00 de Madrid (UTC+1) = 04/11 23:00Z
        Instant fin = Instant.parse("2027-10-20T10:00:00Z");
        assertThat(PlazoBorrado.toca(FINALIZADA, fin, null, Instant.parse("2027-11-04T22:59:59Z"))).isFalse();
        assertThat(PlazoBorrado.toca(FINALIZADA, fin, null, Instant.parse("2027-11-04T23:00:00Z"))).isTrue();
    }

    // --- ultimoDia ---

    @Test
    void ultimoDiaEsElDiaAnteriorAlCierre() {
        assertThat(PlazoBorrado.ultimoDia(FIN)).isEqualTo(LocalDate.of(2027, 6, 27));
        assertThat(PlazoBorrado.ultimoDia(Instant.parse("2027-06-12T22:30:00Z"))).isEqualTo(LocalDate.of(2027, 6, 28));
        assertThat(PlazoBorrado.ultimoDia(Instant.parse("2027-10-20T10:00:00Z"))).isEqualTo(LocalDate.of(2027, 11, 4));
    }

    @Test
    void ultimoDiaSinFechaFinEsNulo() {
        assertThat(PlazoBorrado.ultimoDia(null)).isNull();
    }

    // --- atrasado ---

    @Test
    void atrasadoSoloPasadaUnaHoraDelCierre() {
        Instant unaHora = CIERRE.plusSeconds(3600);
        assertThat(PlazoBorrado.atrasado(FINALIZADA, FIN, null, CIERRE)).isFalse();
        assertThat(PlazoBorrado.atrasado(FINALIZADA, FIN, null, unaHora)).isFalse();
        assertThat(PlazoBorrado.atrasado(FINALIZADA, FIN, null, unaHora.plusSeconds(1))).isTrue();
    }

    @Test
    void atrasadoNoSiYaSeBorroNiSiNoEstaFinalizada() {
        Instant tarde = CIERRE.plusSeconds(7200);
        assertThat(PlazoBorrado.atrasado(FINALIZADA, FIN, CIERRE, tarde)).isFalse();
        assertThat(PlazoBorrado.atrasado(EstadoCompeticion.EN_CURSO, FIN, null, tarde)).isFalse();
    }

    @Test
    void sinFechaFinNuncaEstaAtrasado() {
        assertThat(PlazoBorrado.atrasado(FINALIZADA, null, null, Instant.parse("2030-01-01T00:00:00Z"))).isFalse();
    }

    // --- sinFinalizar ---

    @Test
    void sinFinalizarDesdeLas0000DelDia16TrasElEvento() {
        LocalDate evento = LocalDate.of(2027, 6, 12);
        for (EstadoCompeticion estado : new EstadoCompeticion[] {
                EstadoCompeticion.INSCRIPCION_ABIERTA, EstadoCompeticion.EN_CURSO}) {
            assertThat(PlazoBorrado.sinFinalizar(estado, evento, Instant.parse("2027-06-27T21:59:59Z"))).isFalse();
            assertThat(PlazoBorrado.sinFinalizar(estado, evento, Instant.parse("2027-06-27T22:00:00Z"))).isTrue();
        }
    }

    @Test
    void sinFinalizarNuncaEnBorradorNiFinalizada() {
        LocalDate evento = LocalDate.of(2027, 6, 12);
        Instant mucho = Instant.parse("2030-01-01T00:00:00Z");
        assertThat(PlazoBorrado.sinFinalizar(EstadoCompeticion.BORRADOR, evento, mucho)).isFalse();
        assertThat(PlazoBorrado.sinFinalizar(FINALIZADA, evento, mucho)).isFalse();
    }

    // --- diaEnMadrid ---

    @Test
    void diaEnMadridEsElDiaLocal() {
        assertThat(PlazoBorrado.diaEnMadrid(Instant.parse("2027-06-27T22:00:05Z"))).isEqualTo(LocalDate.of(2027, 6, 28));
        assertThat(PlazoBorrado.diaEnMadrid(Instant.parse("2027-06-27T21:59:59Z"))).isEqualTo(LocalDate.of(2027, 6, 27));
    }

    @Test
    void elCierreEsElMismoDeLaSesionDeSoloLectura() {
        // el borrado toca justo cuando la sesión de solo lectura deja de valer (D3, D15)
        assertThat(PlazoLectura.vigente(FINALIZADA, FIN, CIERRE)).isFalse();
        assertThat(PlazoBorrado.toca(FINALIZADA, FIN, null, CIERRE)).isTrue();
        assertThat(PlazoLectura.vigente(FINALIZADA, FIN, CIERRE.minusSeconds(1))).isTrue();
        assertThat(PlazoBorrado.toca(FINALIZADA, FIN, null, CIERRE.minusSeconds(1))).isFalse();
    }
}
