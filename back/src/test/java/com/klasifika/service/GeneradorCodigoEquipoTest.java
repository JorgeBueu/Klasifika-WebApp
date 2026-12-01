package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GeneradorCodigoEquipoTest {

    @Test
    void generaCodigosDeSeisSimbolosDelAlfabeto() {
        GeneradorCodigoEquipo generador = new GeneradorCodigoEquipo();
        for (int i = 0; i < 10_000; i++) {
            String codigo = generador.nuevo();
            assertThat(codigo).hasSize(6);
            assertThat(CodigoEquipo.normalizar(codigo)).contains(codigo);
            assertThat(codigo).doesNotContain("O", "0", "I", "1", "L");
        }
    }
}
