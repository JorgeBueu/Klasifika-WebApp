package com.klasifika.dto;

import java.util.List;

/**
 * Ficha de un equipo para el organizador (RF32, spec 009 RF10): todas sus pruebas, primero los
 * bloques y después las vías, con el nivel de cada integrante que ha entrado o "Sen rexistrar", y
 * además el estado de la competición, la categoría, la posición, el empate, los puntos totales y el
 * resumen por persona, todo de la misma lectura que la clasificación.
 */
public record FichaEquipoDto(Long equipoId, String equipoNombre, int numIntentos, List<PuntuacionDto> niveles,
                             List<IntegranteDto> integrantes, List<PruebaResultadosDto> pruebas,
                             String estadoCompeticion, Long categoriaId, String categoriaNombre,
                             int posicion, boolean empate, int puntos, List<ResumenPersonaDto> personas) {
}
