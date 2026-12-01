package com.klasifika.dto;

/**
 * Paso 2 de RF38: el PIN temporal (pinActual) y el PIN que el participante elige (pinNovo).
 * toString() enmascara los dos (D12).
 */
public record PinNovoRequest(String codigo, Long participanteId, String pinActual, String pinNovo) {

    @Override
    public String toString() {
        return "PinNovoRequest[codigo=" + codigo + ", participanteId=" + participanteId
                + ", pinActual=****, pinNovo=****]";
    }
}
