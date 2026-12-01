package com.klasifika.service;

import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/**
 * Reglas del PIN de 4 cifras (D3, RF10, RF11). Las constantes del bloqueo (5 fallos, 15 minutos,
 * 3 bloqueos) viven en {@code Participante}, que es quien las aplica; aquí no se repiten.
 */
public final class ReglasPin {

    // [0-9] a propósito: la clase de caracteres "dígito" abreviada aceptaría cifras de otros alfabetos
    private static final Pattern FORMATO = Pattern.compile("^[0-9]{4}$");

    private ReglasPin() {
    }

    /** Exactamente 4 cifras. El PIN viaja como texto para no perder el 0 inicial ("0123"). */
    public static boolean bienFormado(String pin) {
        return pin != null && FORMATO.matcher(pin).matches();
    }

    /**
     * RF11, solo para PIN bien formados: 4 cifras iguales (7777), secuencia ascendente (3456) o
     * descendente (6543), o dos cifras distintas alternadas (6969). Sin vuelta: 8901 vale.
     */
    public static boolean esTrivial(String pin) {
        int a = pin.charAt(0), b = pin.charAt(1), c = pin.charAt(2), d = pin.charAt(3);
        boolean iguales = a == b && b == c && c == d;
        boolean ascendente = b == a + 1 && c == b + 1 && d == c + 1;
        boolean descendente = b == a - 1 && c == b - 1 && d == c - 1;
        boolean alternado = a == c && b == d && a != b;
        return iguales || ascendente || descendente || alternado;
    }

    /** Valida un PIN que se está eligiendo: 400 PIN_INVALIDO o 400 PIN_DEMASIADO_FACIL. */
    public static void validarNuevo(String pin) {
        if (!bienFormado(pin)) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PIN_INVALIDO);
        }
        if (esTrivial(pin)) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PIN_DEMASIADO_FACIL);
        }
    }
}
