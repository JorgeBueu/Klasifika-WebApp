package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** D4 y RF20: token aleatorio de 256 bits y resumen SHA-256 determinista. */
class TokenSesionTest {

    private final TokenSesion tokens = new TokenSesion();

    @Test
    void elTokenTiene43CaracteresBase64UrlSinRelleno() {
        TokenSesion.Generado g = tokens.generar();
        assertThat(g.claro()).matches("^[A-Za-z0-9_-]{43}$");
    }

    @Test
    void milTokensNoSeRepiten() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            vistos.add(tokens.generar().claro());
        }
        assertThat(vistos).hasSize(1000);
    }

    @Test
    void elResumenEsSha256EnHexadecimalYDeterminista() {
        TokenSesion.Generado g = tokens.generar();
        assertThat(g.resumen()).matches("^[0-9a-f]{64}$").isNotEqualTo(g.claro());
        assertThat(tokens.resumen(g.claro())).isEqualTo(g.resumen());
        assertThat(tokens.resumen(g.claro())).isEqualTo(tokens.resumen(g.claro()));
        // valor conocido de SHA-256("abc")
        assertThat(tokens.resumen("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void formatoValidoRechazaLoQueNoEsUnTokenNuestro() {
        String bueno = tokens.generar().claro();
        assertThat(tokens.formatoValido(bueno)).isTrue();
        assertThat(tokens.formatoValido(null)).isFalse();
        assertThat(tokens.formatoValido(bueno.substring(1))).isFalse();        // 42 caracteres
        assertThat(tokens.formatoValido(bueno + "A")).isFalse();               // 44 caracteres
        assertThat(tokens.formatoValido(bueno.substring(1) + "+")).isFalse();  // carácter fuera
        assertThat(tokens.formatoValido("a.b.c")).isFalse();
    }

    @Test
    void elTokenNoSeEscribeEnElToStringDelResultado() {
        TokenSesion.Generado g = tokens.generar();
        assertThat(g.toString()).doesNotContain(g.claro());
    }
}
