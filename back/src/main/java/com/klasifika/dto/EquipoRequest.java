package com.klasifika.dto;

/**
 * Alta y edición de una inscripción. {@code tallaCamiseta} solo cuenta en "Editar" de una
 * competición individual (spec 004, RF8); en parejas se ignora.
 */
public record EquipoRequest(String nombre, Long categoriaId, String tallaCamiseta) {
}
