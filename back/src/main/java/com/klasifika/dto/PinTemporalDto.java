package com.klasifika.dto;

/** Respuesta de "Restablecer PIN": el único sitio donde un PIN sale del servidor (RF40). */
public record PinTemporalDto(String pinTemporal) {

    @Override
    public String toString() {
        return "PinTemporalDto[pinTemporal=****]";
    }
}
