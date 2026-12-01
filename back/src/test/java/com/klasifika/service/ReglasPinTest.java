package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.klasifika.error.NegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

/** RF10 y RF11: formato del PIN y PIN triviales. */
class ReglasPinTest {

    @ParameterizedTest
    @ValueSource(strings = {"0000", "7777", "9999", "1234", "0123", "3456", "6789",
            "6543", "3210", "9876", "1212", "6969", "9090"})
    void lasCuatroFamiliasDePinTrivialesSeDetectan(String pin) {
        assertThat(ReglasPin.esTrivial(pin)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"8901", "2109", "1122", "2580", "1990", "4827", "1235", "1213", "0001"})
    void lasSecuenciasNoDanLaVueltaYElRestoNoEsTrivial(String pin) {
        assertThat(ReglasPin.esTrivial(pin)).isFalse();
    }

    @Test
    void hayExactamente114PinTriviales() {
        long triviales = 0;
        for (int i = 0; i < 10_000; i++) {
            if (ReglasPin.esTrivial(String.format("%04d", i))) {
                triviales++;
            }
        }
        assertThat(triviales).isEqualTo(114);   // 10 + 7 + 7 + 90 (plan, D3)
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"123", "12345", "12a4", " 123", "12 4", "١٢٣٤"})
    void unPinQueNoSonExactamenteCuatroCifrasEstaMalFormado(String pin) {
        assertThat(ReglasPin.bienFormado(pin)).isFalse();
        assertThatThrownBy(() -> ReglasPin.validarNuevo(pin))
                .isInstanceOfSatisfying(NegocioException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCodigos()).containsExactly("PIN_INVALIDO");
                });
    }

    @Test
    void conservaElCeroInicial() {
        assertThat(ReglasPin.bienFormado("0123")).isTrue();
        assertThat(ReglasPin.bienFormado("4827")).isTrue();
    }

    @Test
    void validarNuevoRechazaUnPinTrivialConSuPropioCodigo() {
        assertThatThrownBy(() -> ReglasPin.validarNuevo("6969"))
                .isInstanceOfSatisfying(NegocioException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCodigos()).containsExactly("PIN_DEMASIADO_FACIL");
                });
    }

    @Test
    void validarNuevoAceptaUnPinCorrectoYNoTrivial() {
        assertThatCode(() -> ReglasPin.validarNuevo("4827")).doesNotThrowAnyException();
    }
}
