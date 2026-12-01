package com.klasifika.service;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reglas del código de equipo (D1): 6 símbolos de un alfabeto de 31 sin I, L, O, 0 ni 1, para que
 * no se confundan al dictarlo. Se guarda sin guion (K7M4XQ); el cliente lo muestra como K7M-4XQ.
 */
public final class CodigoEquipo {

    public static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    public static final int LONGITUD = 6;

    private static final Pattern FORMATO = Pattern.compile("^[" + ALFABETO + "]{" + LONGITUD + "}$");

    private CodigoEquipo() {
    }

    /**
     * Quita todos los espacios y guiones, pasa a mayúsculas y comprueba el formato.
     * "k7m 4xq", "K7M-4XQ" y "K7M4XQ" dan "K7M4XQ"; "K7M-4X0" (con cero) o "K7M4X" dan vacío.
     */
    public static Optional<String> normalizar(String crudo) {
        if (crudo == null) {
            return Optional.empty();
        }
        String limpio = crudo.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return FORMATO.matcher(limpio).matches() ? Optional.of(limpio) : Optional.empty();
    }
}
