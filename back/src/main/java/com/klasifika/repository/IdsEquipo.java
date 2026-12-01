package com.klasifika.repository;

/** Solo los ids de un equipo y de su competición, sin cargar entidades (D6). */
public record IdsEquipo(Long equipoId, Long competicionId) {
}
