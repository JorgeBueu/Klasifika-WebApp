package com.klasifika.dto;

import java.util.List;

/**
 * Pantalla de registro de una prueba para un equipo (RF25): los niveles del tipo de la prueba y,
 * por cada integrante que ha entrado, lo que tiene registrado. {@code numIntentos} es el número de
 * niveles de bloque de la competición, necesario para los nombres cortos de los bloques (RF37).
 */
public record RegistroPruebaDto(Long pruebaId, String tipo, int numero, int numIntentos,
                                List<PuntuacionDto> niveles, List<IntegranteResultadoDto> integrantes) {
}
