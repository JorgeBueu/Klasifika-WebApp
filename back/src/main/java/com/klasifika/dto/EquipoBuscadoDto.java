package com.klasifika.dto;

import java.util.List;

/**
 * Resultado del buscador de equipos o personas (RF25, RF32). Solo trae los integrantes que han
 * entrado (RF15): un equipo sin nadie dentro no sale nunca.
 */
public record EquipoBuscadoDto(Long equipoId, String equipoNombre, String categoriaNombre,
                               List<IntegranteDto> integrantes) {
}
