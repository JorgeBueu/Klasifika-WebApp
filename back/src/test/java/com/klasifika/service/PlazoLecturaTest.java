package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Spec 010, P1 (RF17, D34, D57): el periodo de solo lectura acaba a las 00:00 (Europe/Madrid) del
 * día 16 contando desde la fecha local de fecha_fin, es decir, a las 23:59:59 del día 15.
 */
class PlazoLecturaTest {

    private static Instant i(String texto) {
        return Instant.parse(texto);
    }

    private static Competicion competicion(EstadoCompeticion estado, Instant fechaFin) {
        Competicion c = new Competicion(new Organizacion("Bonobo"), "San Granito 2027", LocalDate.of(2027, 6, 12));
        c.setEstado(estado);
        c.setFechaFin(fechaFin);
        return c;
    }

    // --- cierre ---

    @Test
    void finalizadaElDoceALasVeintiunaHorasVaHastaElVeintisieteALas235959() {
        // 12/06/2027 21:00 Madrid (verano, UTC+2) = 19:00Z; el cierre es el 28/06 a las 00:00 Madrid
        assertThat(PlazoLectura.cierre(i("2027-06-12T19:00:00Z"))).isEqualTo(i("2027-06-27T22:00:00Z"));
    }

    @Test
    void alas2358DeMadridSigueSiendoElMismoDia() {
        assertThat(PlazoLectura.cierre(i("2027-06-12T21:58:00Z"))).isEqualTo(i("2027-06-27T22:00:00Z"));
    }

    @Test
    void alas0030DeMadridYaEsElDiaSiguienteAunqueEnUtcSeaElDoce() {
        // 13/06/2027 00:30 Madrid = 12/06 22:30Z
        assertThat(PlazoLectura.cierre(i("2027-06-12T22:30:00Z"))).isEqualTo(i("2027-06-28T22:00:00Z"));
    }

    @Test
    void siEnElPlazoCambiaLaHoraElCierreSigueSiendoLaMedianocheDeMadrid() {
        // 20/10/2027 20:00 Madrid (verano) -> el 05/11 a las 00:00 ya es horario de invierno (UTC+1)
        assertThat(PlazoLectura.cierre(i("2027-10-20T18:00:00Z"))).isEqualTo(i("2027-11-04T23:00:00Z"));
    }

    // --- vigente ---

    @Test
    void vigenteJustoAntesDelCierreYNoEnElCierre() {
        Instant fin = i("2027-06-12T19:00:00Z");
        assertThat(PlazoLectura.vigente(EstadoCompeticion.FINALIZADA, fin, i("2027-06-27T21:59:59Z"))).isTrue();
        assertThat(PlazoLectura.vigente(EstadoCompeticion.FINALIZADA, fin, i("2027-06-27T22:00:00Z"))).isFalse();
    }

    @Test
    void soloVigenteEnFinalizada() {
        Instant fin = i("2027-06-12T19:00:00Z");
        assertThat(PlazoLectura.vigente(EstadoCompeticion.EN_CURSO, fin, fin)).isFalse();
        assertThat(PlazoLectura.vigente(EstadoCompeticion.INSCRIPCION_ABIERTA, fin, fin)).isFalse();
    }

    @Test
    void sinFechaFinNoHayPeriodo() {
        assertThat(PlazoLectura.vigente(EstadoCompeticion.FINALIZADA, null, i("2027-06-12T19:00:00Z"))).isFalse();
    }

    // --- comprobarSesion ---

    @Test
    void comprobarSesionLanzaSesionFinalizadaSoloEnFinalizadaSinPeriodo() {
        Instant fin = i("2027-06-12T19:00:00Z");
        Clock dentro = Clock.fixed(i("2027-06-20T10:00:00Z"), ZoneOffset.UTC);
        Clock fuera = Clock.fixed(i("2027-06-27T22:00:00Z"), ZoneOffset.UTC);

        assertThatCode(() -> PlazoLectura.comprobarSesion(competicion(EstadoCompeticion.FINALIZADA, fin), dentro))
                .doesNotThrowAnyException();
        assertThatCode(() -> PlazoLectura.comprobarSesion(competicion(EstadoCompeticion.EN_CURSO, null), fuera))
                .doesNotThrowAnyException();

        for (Competicion c : new Competicion[] {competicion(EstadoCompeticion.FINALIZADA, fin),
                competicion(EstadoCompeticion.FINALIZADA, null)}) {
            assertThatThrownBy(() -> PlazoLectura.comprobarSesion(c, fuera))
                    .isInstanceOfSatisfying(NegocioException.class, e -> {
                        assertThat(e.getEstado()).isEqualTo(HttpStatus.UNAUTHORIZED);
                        assertThat(e.getCodigos()).containsExactly(CodigoError.SESION_FINALIZADA);
                    });
        }
    }
}
