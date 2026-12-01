package com.klasifika.dto;

import java.util.List;

/** Una prueba de la ficha de un equipo con el nivel de cada integrante (RF32). */
public record PruebaResultadosDto(Long pruebaId, String tipo, int numero,
                                  List<IntegranteResultadoDto> integrantes) {
}
