package com.klasifika.dto;

import java.util.List;

/**
 * Clasificación de todas las categorías vista por un participante (spec 010, RF4, RF5). Con la
 * clasificación oculta solo trae el estado y {@code oculta = true}: sin categorías, sin su equipo y
 * sin su categoría (D21). {@code equipoId} y {@code categoriaId} son los del propio participante,
 * para que el cliente resalte su fila sin comparar nombres.
 */
public record ClasificacionParticipanteDto(String estadoCompeticion, boolean oculta, Long equipoId,
                                           Long categoriaId, List<CategoriaParticipanteDto> categorias) {
}
