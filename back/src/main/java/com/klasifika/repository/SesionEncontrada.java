package com.klasifika.repository;

import com.klasifika.entity.EstadoCompeticion;
import java.time.Instant;

/**
 * Resultado de buscar una sesión de participante por el resumen de su token (filtro de seguridad).
 * {@code fechaFin} hace falta para saber si sigue el periodo de solo lectura (spec 010, P2).
 */
public record SesionEncontrada(Long participanteId, Long equipoId, Long competicionId,
                               EstadoCompeticion estadoCompeticion, Instant fechaFin) {
}
