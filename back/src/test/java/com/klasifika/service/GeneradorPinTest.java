package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GeneradorPinTest {

    @Test
    void generaPinDeCuatroCifrasYNingunoEsTrivial() {
        GeneradorPin generador = new GeneradorPin();
        for (int i = 0; i < 1_000; i++) {
            String pin = generador.temporal();
            assertThat(ReglasPin.bienFormado(pin)).as(pin).isTrue();
            assertThat(ReglasPin.esTrivial(pin)).as(pin).isFalse();
        }
    }

    @Test
    void conservaLosCerosAIzquierdaYNoSiempreGeneraElMismo() {
        GeneradorPin generador = new GeneradorPin();
        Set<String> distintos = new HashSet<>();
        boolean conCeroInicial = false;
        for (int i = 0; i < 5_000; i++) {
            String pin = generador.temporal();
            distintos.add(pin);
            conCeroInicial |= pin.startsWith("0");
        }
        assertThat(distintos.size()).isGreaterThan(1_000);
        assertThat(conCeroInicial).as("con 5.000 PIN, alguno empieza por 0").isTrue();
    }
}
