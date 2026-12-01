package com.klasifika.dto;

/** Participante tal como lo ve el organizador: sin PIN, sesión ni contadores (RF5). */
public record ParticipanteOrgDto(Long id, String nombre, String tallaCamiseta) {
}
