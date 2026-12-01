package com.klasifika.dto;

import java.time.LocalDate;

/**
 * Fila de la lista de competiciones. Las cifras (equipos y personas inscritas) son solo
 * informativas: las usa el diálogo de eliminar para avisar de lo que se borrará (RF3).
 * {@code sinFinalizar}: spec 012, RF13 (pasados 15 días del evento sin finalizar).
 */
public record CompeticionResumenDto(Long id, String nombre, LocalDate fechaEvento, String estado, int personasPorEquipo,
                                    long totalEquipos, long totalParticipantes, boolean sinFinalizar) {
}
