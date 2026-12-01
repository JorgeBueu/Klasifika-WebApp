package com.klasifika.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Spec 012, B3 (RF3, D1, D10, D34): anonimizar deja la fila vacía sin tocar la fecha de alta. */
class ParticipanteTest {

    private static final Instant ALTA = Instant.parse("2027-06-10T10:00:00Z");
    private static final Instant AHORA = Instant.parse("2027-06-12T10:00:00Z");

    @Test
    void anonimizarVaciaLosDatosPersonalesYLosDelPin() {
        Participante marta = new Participante(null, "Marta", TallaCamiseta.M, "hash-pin", ALTA);
        marta.abrirSesion("hash-sesion");
        marta.restablecerPin("hash-temporal");
        for (int i = 0; i < 5; i++) {
            marta.registrarFallo(AHORA);   // el 5.º abre el primer bloqueo
        }

        marta.anonimizar("Integrante 1");

        assertThat(marta.getNombre()).isEqualTo("Integrante 1");
        assertThat(marta.getTallaCamiseta()).isNull();
        assertThat(marta.getHashTokenSesion()).isNull();
        assertThat(marta.getHashPin()).isNull();
        assertThat(marta.isPinTemporal()).isFalse();
        assertThat(marta.getIntentosPinFallidos()).isZero();
        assertThat(marta.getBloqueosPinSeguidos()).isZero();
        assertThat(marta.getFechaBloqueoPin()).isNull();
    }

    @Test
    void anonimizarConservaLaFechaDeAlta() {
        Participante lucia = new Participante(null, "Lucía", TallaCamiseta.S, "hash-pin", ALTA);

        lucia.anonimizar("Integrante 2");

        assertThat(lucia.getFechaAlta()).isEqualTo(ALTA);
    }
}
