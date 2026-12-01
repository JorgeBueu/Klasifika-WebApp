package com.klasifika.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Catálogo de los 11 niveles de puntuación posibles (spec 004, RF15): BLOQUE_INTENTO_1..5,
 * VIA_ZONA_1..5 y VIA_SIN_ZONA. La clave (name()) es la identidad del nivel: el intento k es
 * siempre BLOQUE_INTENTO_k, sea o no el último ("ou máis" no está en la clave). Cuántos niveles
 * tiene una competición no se guarda: es el número de filas de PUNTUACION de cada tipo.
 */
public enum NivelPuntuacion {
    BLOQUE_INTENTO_1(TipoPrueba.BLOQUE, 1),
    BLOQUE_INTENTO_2(TipoPrueba.BLOQUE, 2),
    BLOQUE_INTENTO_3(TipoPrueba.BLOQUE, 3),
    BLOQUE_INTENTO_4(TipoPrueba.BLOQUE, 4),
    BLOQUE_INTENTO_5(TipoPrueba.BLOQUE, 5),
    VIA_ZONA_1(TipoPrueba.VIA, 1),
    VIA_ZONA_2(TipoPrueba.VIA, 2),
    VIA_ZONA_3(TipoPrueba.VIA, 3),
    VIA_ZONA_4(TipoPrueba.VIA, 4),
    VIA_ZONA_5(TipoPrueba.VIA, 5),
    /** "Sen zona": posición 0; va siempre al final de las vías. */
    VIA_SIN_ZONA(TipoPrueba.VIA, 0);

    public static final int MIN_NIVELES = 1;
    public static final int MAX_NIVELES = 5;
    public static final int NIVELES_POR_DEFECTO = 3;

    private final TipoPrueba tipo;
    private final int posicion;

    NivelPuntuacion(TipoPrueba tipo, int posicion) {
        this.tipo = tipo;
        this.posicion = posicion;
    }

    public TipoPrueba getTipo() {
        return tipo;
    }

    public int getPosicion() {
        return posicion;
    }

    public boolean esSinZona() {
        return this == VIA_SIN_ZONA;
    }

    /** El nivel con esa clave, o vacío si no es ninguno de los 11 (p. ej. BLOQUE_INTENTO_3_O_MAS). */
    public static Optional<NivelPuntuacion> desde(String clave) {
        for (NivelPuntuacion nivel : values()) {
            if (nivel.name().equals(clave)) {
                return Optional.of(nivel);
            }
        }
        return Optional.empty();
    }

    /**
     * Niveles de un tipo con n intentos o zonas, en orden de pantalla: BLOQUE -> intentos 1..n;
     * VIA -> zonas 1..n y al final "Sen zona" (está declarado el último, así que ya sale al final).
     */
    public static List<NivelPuntuacion> activos(TipoPrueba tipo, int n) {
        List<NivelPuntuacion> lista = new ArrayList<>();
        for (NivelPuntuacion nivel : values()) {
            if (nivel.tipo == tipo && nivel.existeCon(n)) {
                lista.add(nivel);
            }
        }
        return lista;
    }

    /** Orden guardado (posición en pantalla) con n intentos o zonas: "Sen zona" es n + 1. */
    public int orden(int n) {
        return esSinZona() ? n + 1 : posicion;
    }

    /** ¿Existe este nivel cuando el tipo tiene n intentos o zonas? "Sen zona" siempre existe. */
    public boolean existeCon(int n) {
        return esSinZona() || posicion <= n;
    }
}
