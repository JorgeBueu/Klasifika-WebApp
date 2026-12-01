package com.klasifika.dto;

import java.util.List;

/**
 * Puntos de un integrante del equipo (RF22). {@code resultados} solo trae las pruebas con
 * resultado (el resto cuenta 0); {@code propio} marca al participante de la sesión.
 */
public record PuntosIntegranteDto(Long participanteId, String nombre, boolean propio,
                                  List<ResultadoPruebaDto> resultados, int puntosBloques,
                                  int puntosVias, int total) {
}
