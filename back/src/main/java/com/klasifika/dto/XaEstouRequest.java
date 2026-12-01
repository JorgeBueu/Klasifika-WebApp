package com.klasifika.dto;

/**
 * "Xa estou no equipo": el participante elige su nombre de la lista (se envía su id, no el nombre
 * escrito) y escribe su PIN. toString() enmascara el PIN por si alguna vez se registrase (D12).
 */
public record XaEstouRequest(String codigo, Long participanteId, String pin) {

    @Override
    public String toString() {
        return "XaEstouRequest[codigo=" + codigo + ", participanteId=" + participanteId + ", pin=****]";
    }
}
