package com.klasifika.dto;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Datos de la dirección pública para el organizador (spec 011, RF2, D59, P10). {@code caducaEn} es el
 * primer instante en que ya no vale (solo en FINALIZADA con fecha_fin; si no, null); {@code ultimoDia}
 * es el último día que vale, en Europe/Madrid (el "DD/MM/AAAA" de "A ligazón pública caducou o ...");
 * {@code caducada} es true si ya no vale.
 */
public record LigazonPublicaDto(String codigo, Instant caducaEn, LocalDate ultimoDia, boolean caducada) {
}
