package com.klasifika.service;

import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * Spec 011, P1 (RF1, D35): el código público de una competición, 12 caracteres del alfabeto de los
 * códigos de equipo (31 símbolos, unos 8·10^17 combinaciones). Se genera con SecureRandom y no cambia
 * nunca. Es una clase pura, sin Spring ni base de datos.
 *
 * <p>La migración V7 también usa {@link #nuevo()}: si algún día cambia esta clase, V7 no debe cambiar
 * de comportamiento (las migraciones ya aplicadas no se repiten).
 */
public final class CodigoPublico {

    public static final int LONGITUD = 12;

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final Pattern FORMATO =
            Pattern.compile("^[" + CodigoEquipo.ALFABETO + "]{" + LONGITUD + "}$");

    private CodigoPublico() {
    }

    /** 12 caracteres del alfabeto; nextInt(31) no tiene sesgo, a diferencia de nextInt() % 31. */
    public static String nuevo() {
        StringBuilder codigo = new StringBuilder(LONGITUD);
        for (int i = 0; i < LONGITUD; i++) {
            codigo.append(CodigoEquipo.ALFABETO.charAt(ALEATORIO.nextInt(CodigoEquipo.ALFABETO.length())));
        }
        return codigo.toString();
    }

    /** true si son exactamente 12 caracteres del alfabeto, en mayúsculas (sin normalizar nada). */
    public static boolean valido(String codigo) {
        // "$" de Java acepta un salto de línea final: matches() sobre todo el texto lo evita
        return codigo != null && FORMATO.matcher(codigo).matches();
    }
}
