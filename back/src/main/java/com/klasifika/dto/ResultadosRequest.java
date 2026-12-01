package com.klasifika.dto;

import java.util.List;

/**
 * Envío de resultados del monitor o del organizador (RF27, RF31): una lista de (participante, nivel
 * por su clave) que se guarda entera o no se guarda nada.
 */
public record ResultadosRequest(List<ResultadoItem> resultados) {

    public record ResultadoItem(Long participanteId, String etiqueta) {
    }
}
