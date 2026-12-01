package com.klasifika.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** RF37 y RF40: contadores y bloqueos del PIN, sin Spring ni base de datos. */
class ParticipantePinTest {

    private static final Instant T0 = Instant.parse("2027-06-19T10:00:00Z");

    private Participante marta;

    @BeforeEach
    void preparar() {
        marta = new Participante(null, "Marta", TallaCamiseta.M, "hash-pin", T0);
    }

    private void fallar(int veces, Instant ahora) {
        for (int i = 0; i < veces; i++) {
            marta.registrarFallo(ahora);
        }
    }

    @Test
    void losFallosDel1Al4DejanElPinLibre() {
        for (int i = 1; i <= 4; i++) {
            assertThat(marta.registrarFallo(T0)).isEqualTo(EstadoPin.LIBRE);
            assertThat(marta.getIntentosPinFallidos()).isEqualTo((short) i);
        }
        assertThat(marta.estadoPin(T0)).isEqualTo(EstadoPin.LIBRE);
    }

    @Test
    void elQuintoFalloBloqueaConElContadorDeFallosACero() {
        fallar(4, T0);

        assertThat(marta.registrarFallo(T0)).isEqualTo(EstadoPin.BLOQUEADO);
        assertThat(marta.getIntentosPinFallidos()).isZero();
        assertThat(marta.getBloqueosPinSeguidos()).isEqualTo((short) 1);
        assertThat(marta.finBloqueo()).isEqualTo(T0.plus(Duration.ofMinutes(15)));
    }

    @Test
    void duranteQuinceMinutosEstaBloqueadoYALosQuinceLibre() {
        fallar(5, T0);

        assertThat(marta.estadoPin(T0.plus(Duration.ofMinutes(14)))).isEqualTo(EstadoPin.BLOQUEADO);
        assertThat(marta.estadoPin(T0.plus(Duration.ofMinutes(15)))).isEqualTo(EstadoPin.LIBRE);
        // el contador de bloqueos seguidos se conserva: cuenta para el tercer bloqueo
        assertThat(marta.getBloqueosPinSeguidos()).isEqualTo((short) 1);
        assertThat(marta.getFechaBloqueoPin()).isNull();
    }

    @Test
    void elTercerBloqueoSeguidoEsDefinitivoAunquePasenDias() {
        fallar(5, T0);
        Instant segundo = T0.plus(Duration.ofMinutes(20));
        fallar(5, segundo);
        Instant tercero = segundo.plus(Duration.ofMinutes(20));
        for (int i = 1; i < 5; i++) {
            assertThat(marta.registrarFallo(tercero)).isEqualTo(EstadoPin.LIBRE);
        }
        assertThat(marta.registrarFallo(tercero)).isEqualTo(EstadoPin.DEFINITIVO);

        assertThat(marta.estadoPin(tercero)).isEqualTo(EstadoPin.DEFINITIVO);
        assertThat(marta.estadoPin(tercero.plus(Duration.ofDays(5)))).isEqualTo(EstadoPin.DEFINITIVO);
    }

    @Test
    void unAciertoPoneTodoACero() {
        fallar(5, T0);
        fallar(3, T0.plus(Duration.ofMinutes(20)));

        marta.registrarAcierto();

        assertThat(marta.getIntentosPinFallidos()).isZero();
        assertThat(marta.getBloqueosPinSeguidos()).isZero();
        assertThat(marta.getFechaBloqueoPin()).isNull();
        assertThat(marta.estadoPin(T0)).isEqualTo(EstadoPin.LIBRE);
    }

    @Test
    void restablecerPinQuitaElBloqueoDefinitivoYVaciaLaSesion() {
        marta.abrirSesion("resumen-de-sesion");
        fallar(5, T0);
        fallar(5, T0.plus(Duration.ofMinutes(20)));
        fallar(5, T0.plus(Duration.ofMinutes(40)));
        assertThat(marta.estadoPin(T0.plus(Duration.ofDays(1)))).isEqualTo(EstadoPin.DEFINITIVO);

        marta.restablecerPin("hash-temporal");

        assertThat(marta.estadoPin(T0.plus(Duration.ofDays(1)))).isEqualTo(EstadoPin.LIBRE);
        assertThat(marta.getHashPin()).isEqualTo("hash-temporal");
        assertThat(marta.isPinTemporal()).isTrue();
        assertThat(marta.getHashTokenSesion()).isNull();
        assertThat(marta.getIntentosPinFallidos()).isZero();
        assertThat(marta.getBloqueosPinSeguidos()).isZero();
    }

    @Test
    void fijarPinPropioQuitaLaMarcaDeTemporal() {
        marta.restablecerPin("hash-temporal");

        marta.fijarPinPropio("hash-propio");

        assertThat(marta.getHashPin()).isEqualTo("hash-propio");
        assertThat(marta.isPinTemporal()).isFalse();
    }

    @Test
    void abrirSesionSustituyeLaAnterior() {
        marta.abrirSesion("primera");
        marta.abrirSesion("segunda");
        assertThat(marta.getHashTokenSesion()).isEqualTo("segunda");
    }
}
