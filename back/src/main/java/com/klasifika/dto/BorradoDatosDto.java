package com.klasifika.dto;

import java.time.LocalDate;

/**
 * Spec 012, RF11. {@code ultimoDia}: último día del plazo (solo FINALIZADA con fecha_fin; si no, null).
 * {@code diaBorrado}: día de Madrid del borrado (null si aún no). {@code atrasado}: RF19.
 * {@code sinFinalizar}: RF13 (solo INSCRIPCION_ABIERTA y EN_CURSO). Solo lo recibe el organizador.
 */
public record BorradoDatosDto(LocalDate ultimoDia, LocalDate diaBorrado, boolean atrasado, boolean sinFinalizar) {
}
