package com.klasifika.dto;

import java.util.List;

/**
 * Lo que ve quien escribe un código válido (RF14). No dice nada de PIN temporales ni de
 * bloqueos, ni lleva tallas, resúmenes o tokens.
 */
public record EquipoPublicoDto(String competicionNombre, String organizacionNombre, Long equipoId,
                               String equipoNombre, String categoriaNombre,
                               List<IntegranteDto> integrantes, int plazasLibres, int personasPorEquipo,
                               String estadoCompeticion) {
}
