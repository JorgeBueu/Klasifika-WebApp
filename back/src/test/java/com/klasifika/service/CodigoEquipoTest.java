package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** RF7 y RF13: normalización y formato del código de equipo. */
class CodigoEquipoTest {

    @Test
    void minusculasEspaciosYGuionDanElMismoCodigo() {
        assertThat(CodigoEquipo.normalizar("k7m 4xq")).contains("K7M4XQ");
        assertThat(CodigoEquipo.normalizar("K7M-4XQ")).contains("K7M4XQ");
        assertThat(CodigoEquipo.normalizar("K7M4XQ")).contains("K7M4XQ");
        assertThat(CodigoEquipo.normalizar("  k7m - 4 x q ")).contains("K7M4XQ");
    }

    @Test
    void unCodigoQueNoCumpleElFormatoNoPasa() {
        assertThat(CodigoEquipo.normalizar("K7M-4X0")).isEmpty();   // cero
        assertThat(CodigoEquipo.normalizar("K7M4X")).isEmpty();     // corto
        assertThat(CodigoEquipo.normalizar("K7M4XQZ")).isEmpty();   // largo
        assertThat(CodigoEquipo.normalizar("I7M4XQ")).isEmpty();    // la I no está en el alfabeto
        assertThat(CodigoEquipo.normalizar("L7M4XQ")).isEmpty();
        assertThat(CodigoEquipo.normalizar("O7M4XQ")).isEmpty();
        assertThat(CodigoEquipo.normalizar("K1M4XQ")).isEmpty();
        assertThat(CodigoEquipo.normalizar("")).isEmpty();
        assertThat(CodigoEquipo.normalizar(null)).isEmpty();
    }

    @Test
    void elAlfabetoTiene31SimbolosSinLosConfundibles() {
        assertThat(CodigoEquipo.ALFABETO).hasSize(31);
        assertThat(CodigoEquipo.ALFABETO).doesNotContain("I", "L", "O", "0", "1");
    }
}
