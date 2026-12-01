package com.klasifika.dto;

/**
 * Respuesta de una entrada correcta. tokenSesion es el único token que sale del servidor y solo
 * aquí. Con PIN temporal correcto (T3), debeElegirPin = true y los otros dos campos son null.
 * toString() lo enmascara (D12).
 */
public record EntradaDto(boolean debeElegirPin, String tokenSesion, BienvenidaDto participante) {

    @Override
    public String toString() {
        return "EntradaDto[debeElegirPin=" + debeElegirPin + ", tokenSesion=****, participante="
                + participante + "]";
    }
}
