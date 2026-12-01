package com.klasifika.dto;

/**
 * "Unirme ao equipo". El PIN viaja como texto (para conservar el 0 inicial) y toString() lo
 * enmascara por si alguna vez se registrase la petición (D12, RF27).
 */
public record UnirseRequest(String codigo, String nombre, String tallaCamiseta, String pin) {

    @Override
    public String toString() {
        return "UnirseRequest[codigo=" + codigo + ", nombre=" + nombre
                + ", tallaCamiseta=" + tallaCamiseta + ", pin=****]";
    }
}
