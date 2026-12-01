package com.klasifika.dto;

import java.time.Instant;
import java.util.List;

/**
 * Clasificación pública, sin credencial (spec 011, RF3 a RF5). Siempre trae la cabecera (competición,
 * organización, si es individual), el estado y si está oculta. {@code categorias} solo trae datos si la
 * clasificación no está oculta y la competición está en EN_CURSO o FINALIZADA; si no, va vacía.
 * {@code caducaEn} es el primer instante en que la dirección deja de valer (solo en FINALIZADA, D45).
 * Las filas llevan id, nombre, posición, empate y puntos: nunca integrantes (D15, D39, D65).
 */
public record ClasificacionPublicaDto(String competicion, String organizacion, boolean individual,
                                      String estado, boolean oculta, Instant caducaEn,
                                      List<CategoriaParticipanteDto> categorias) {
}
