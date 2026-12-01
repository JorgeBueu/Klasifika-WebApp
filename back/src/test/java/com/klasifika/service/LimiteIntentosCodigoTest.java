package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.klasifika.RelojPrueba;
import com.klasifika.error.NegocioException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** RF39 y D9: 30 fallos en 10 minutos bloquean el origen 15 minutos. */
class LimiteIntentosCodigoTest {

    private RelojPrueba reloj;
    private LimiteIntentosCodigo limite;

    @BeforeEach
    void preparar() {
        reloj = new RelojPrueba();
        limite = new LimiteIntentosCodigo(reloj, 30, Duration.ofMinutes(10), Duration.ofMinutes(15));
    }

    private void fallos(String origen, int n) {
        for (int i = 0; i < n; i++) {
            limite.comprobar(origen);
            limite.registrarFallo(origen);
        }
    }

    /** Hora de reintento con la que se rechaza ahora el origen (falla el test si no está bloqueado). */
    private Instant horaDeReintento(String origen) {
        try {
            limite.comprobar(origen);
        } catch (NegocioException e) {
            return e.getReintentarDesde();
        }
        throw new AssertionError("el origen " + origen + " no está bloqueado");
    }

    @Test
    void veintinueveFallosNoBloquean() {
        fallos("1.1.1.1", 29);
        assertThatCode(() -> limite.comprobar("1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void elFalloTreintaBloqueaQuinceMinutosDesdeEseFallo() {
        Instant inicio = reloj.instant();
        fallos("1.1.1.1", 30);
        assertThatThrownBy(() -> limite.comprobar("1.1.1.1"))
                .isInstanceOfSatisfying(NegocioException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(e.getCodigos()).containsExactly("DEMASIADOS_INTENTOS_CODIGO");
                    assertThat(e.getReintentarDesde()).isEqualTo(inicio.plus(Duration.ofMinutes(15)));
                });
    }

    @Test
    void duranteElBloqueoLaHoraNoCambiaYLosFallosNoLaAlargan() {
        fallos("1.1.1.1", 30);
        Instant hora = horaDeReintento("1.1.1.1");
        reloj.avanzar(Duration.ofMinutes(5));
        limite.registrarFallo("1.1.1.1");
        limite.registrarFallo("1.1.1.1");
        assertThat(horaDeReintento("1.1.1.1")).isEqualTo(hora);
    }

    @Test
    void pasadosQuinceMinutosElOrigenEmpiezaDeCero() {
        fallos("1.1.1.1", 30);
        reloj.avanzar(Duration.ofMinutes(15));
        assertThatCode(() -> limite.comprobar("1.1.1.1")).doesNotThrowAnyException();
        fallos("1.1.1.1", 29);   // de cero: 29 no bloquean
        assertThatCode(() -> limite.comprobar("1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void unaVentanaVencidaVuelveAEmpezar() {
        fallos("1.1.1.1", 29);
        reloj.avanzar(Duration.ofMinutes(11));   // la ventana de 10 minutos ya pasó
        fallos("1.1.1.1", 29);                    // 58 en total, pero no en la misma ventana
        assertThatCode(() -> limite.comprobar("1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void origenesDistintosNoSeAfectan() {
        fallos("1.1.1.1", 30);
        assertThatCode(() -> limite.comprobar("2.2.2.2")).doesNotThrowAnyException();
    }

    @Test
    void comprobarSinFallosNuncaBloqueaNiCuenta() {
        for (int i = 0; i < 500; i++) {
            limite.comprobar("1.1.1.1");
        }
        fallos("1.1.1.1", 29);
        assertThatCode(() -> limite.comprobar("1.1.1.1")).doesNotThrowAnyException();
    }
}
