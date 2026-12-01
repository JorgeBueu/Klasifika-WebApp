package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Spec 011, RF1 (P1): el código público de 12 caracteres del alfabeto de los códigos de equipo. */
class CodigoPublicoTest {

    @Test
    void nuevoDa12CaracteresDelAlfabeto() {
        for (int i = 0; i < 200; i++) {
            String codigo = CodigoPublico.nuevo();
            assertThat(codigo).hasSize(12);
            assertThat(codigo.chars().allMatch(c -> CodigoEquipo.ALFABETO.indexOf(c) >= 0)).isTrue();
            assertThat(CodigoPublico.valido(codigo)).isTrue();
        }
    }

    @Test
    void diezMilCodigosNoSeRepiten() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            vistos.add(CodigoPublico.nuevo());
        }
        assertThat(vistos).hasSize(10_000);
    }

    @Test
    void validoAceptaUnCodigoBuenoYRechazaElResto() {
        assertThat(CodigoPublico.valido("K7M4XQ2ABCDE")).isTrue();
        assertThat(CodigoPublico.valido("K7M4XQ2ABCD")).isFalse();      // 11
        assertThat(CodigoPublico.valido("K7M4XQ2ABCDEF")).isFalse();    // 13
        assertThat(CodigoPublico.valido("k7m4xq2abcde")).isFalse();     // minúsculas
        assertThat(CodigoPublico.valido("K7M4XQ2ABCD0")).isFalse();     // cero
        assertThat(CodigoPublico.valido("K7M4XQ2ABCDO")).isFalse();
        assertThat(CodigoPublico.valido("K7M4XQ2ABCD1")).isFalse();
        assertThat(CodigoPublico.valido("K7M4XQ2ABCDI")).isFalse();
        assertThat(CodigoPublico.valido("K7M4XQ2ABCDL")).isFalse();
        assertThat(CodigoPublico.valido("K7M4XQ2ABCD\n")).isFalse();    // salto de línea final
        assertThat(CodigoPublico.valido("")).isFalse();
        assertThat(CodigoPublico.valido(null)).isFalse();
    }
}
