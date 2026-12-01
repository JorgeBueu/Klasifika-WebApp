package com.klasifika.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** RF15: el catálogo de los 11 niveles posibles y cómo se eligen los que tiene una competición. */
class NivelPuntuacionTest {

    @Test
    void hayExactamenteOnceNiveles() {
        assertThat(NivelPuntuacion.values()).hasSize(11);
        assertThat(contar(TipoPrueba.BLOQUE)).isEqualTo(5);
        assertThat(contar(TipoPrueba.VIA)).isEqualTo(6);
    }

    @Test
    void lasClavesSonLasDeLaCheckDeLaMigracion() {
        assertThat(Arrays.stream(NivelPuntuacion.values()).map(Enum::name).toList()).containsExactly(
                "BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2", "BLOQUE_INTENTO_3", "BLOQUE_INTENTO_4",
                "BLOQUE_INTENTO_5", "VIA_ZONA_1", "VIA_ZONA_2", "VIA_ZONA_3", "VIA_ZONA_4", "VIA_ZONA_5",
                "VIA_SIN_ZONA");
    }

    @Test
    void cadaNivelTieneSuTipoYSuPosicion() {
        assertThat(NivelPuntuacion.BLOQUE_INTENTO_1.getTipo()).isEqualTo(TipoPrueba.BLOQUE);
        assertThat(NivelPuntuacion.BLOQUE_INTENTO_5.getPosicion()).isEqualTo(5);
        assertThat(NivelPuntuacion.VIA_ZONA_1.getTipo()).isEqualTo(TipoPrueba.VIA);
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.getTipo()).isEqualTo(TipoPrueba.VIA);
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.getPosicion()).isZero();
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.esSinZona()).isTrue();
        assertThat(NivelPuntuacion.VIA_ZONA_3.esSinZona()).isFalse();
    }

    @Test
    void activosDeBloqueSonLosIntentosHastaN() {
        assertThat(NivelPuntuacion.activos(TipoPrueba.BLOQUE, 1))
                .containsExactly(NivelPuntuacion.BLOQUE_INTENTO_1);
        assertThat(NivelPuntuacion.activos(TipoPrueba.BLOQUE, 3)).containsExactly(
                NivelPuntuacion.BLOQUE_INTENTO_1, NivelPuntuacion.BLOQUE_INTENTO_2,
                NivelPuntuacion.BLOQUE_INTENTO_3);
        assertThat(NivelPuntuacion.activos(TipoPrueba.BLOQUE, 5)).hasSize(5);
    }

    @Test
    void activosDeViaSonLasZonasHastaNYSenZonaAlFinal() {
        assertThat(NivelPuntuacion.activos(TipoPrueba.VIA, 1)).containsExactly(
                NivelPuntuacion.VIA_ZONA_1, NivelPuntuacion.VIA_SIN_ZONA);
        assertThat(NivelPuntuacion.activos(TipoPrueba.VIA, 5)).containsExactly(
                NivelPuntuacion.VIA_ZONA_1, NivelPuntuacion.VIA_ZONA_2, NivelPuntuacion.VIA_ZONA_3,
                NivelPuntuacion.VIA_ZONA_4, NivelPuntuacion.VIA_ZONA_5, NivelPuntuacion.VIA_SIN_ZONA);
    }

    @Test
    void elOrdenDeSenZonaEsElNumeroDeZonasMasUno() {
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.orden(1)).isEqualTo(2);
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.orden(3)).isEqualTo(4);
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.orden(5)).isEqualTo(6);
        assertThat(NivelPuntuacion.BLOQUE_INTENTO_4.orden(5)).isEqualTo(4);
        assertThat(NivelPuntuacion.VIA_ZONA_2.orden(5)).isEqualTo(2);
    }

    @Test
    void existeConDependeDeLaPosicionYSenZonaSiempreExiste() {
        assertThat(NivelPuntuacion.BLOQUE_INTENTO_3.existeCon(3)).isTrue();
        assertThat(NivelPuntuacion.BLOQUE_INTENTO_4.existeCon(3)).isFalse();
        assertThat(NivelPuntuacion.VIA_ZONA_3.existeCon(2)).isFalse();
        assertThat(NivelPuntuacion.VIA_SIN_ZONA.existeCon(1)).isTrue();
    }

    @Test
    void desdeDevuelveElNivelOVacioSinLanzarNada() {
        assertThat(NivelPuntuacion.desde("VIA_ZONA_4")).contains(NivelPuntuacion.VIA_ZONA_4);
        assertThat(NivelPuntuacion.desde("BLOQUE_INTENTO_3_O_MAS")).isEmpty();
        assertThat(NivelPuntuacion.desde("BLOQUE_INTENTO_6")).isEmpty();
        assertThat(NivelPuntuacion.desde(null)).isEmpty();
    }

    @Test
    void losOrdenesDeCadaTipoVanDel1AlTotal() {
        assertThat(ordenes(TipoPrueba.BLOQUE, 5)).isEqualTo(List.of(1, 2, 3, 4, 5));
        assertThat(ordenes(TipoPrueba.VIA, 3)).isEqualTo(List.of(1, 2, 3, 4));
    }

    private long contar(TipoPrueba tipo) {
        return Arrays.stream(NivelPuntuacion.values()).filter(n -> n.getTipo() == tipo).count();
    }

    private List<Integer> ordenes(TipoPrueba tipo, int n) {
        return NivelPuntuacion.activos(tipo, n).stream().map(x -> x.orden(n)).toList();
    }
}
