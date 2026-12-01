package com.klasifika.repository;

/** Puntos de un equipo: la suma de sus resultados. Un equipo sin resultados no sale (cuenta 0). */
public record PuntosEquipo(Long equipoId, Long puntos) {
}
