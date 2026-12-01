package com.klasifika.dto;

import java.util.List;

/** Equipo para el organizador. El código va sin guion (K7M4XQ); el cliente lo formatea. */
public record EquipoDto(Long id, String nombre, Long categoriaId, String categoriaNombre,
                        String codigo, List<ParticipanteOrgDto> participantes) {
}
