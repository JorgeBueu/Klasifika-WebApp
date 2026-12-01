package com.klasifika.config;

/**
 * Identidad de una sesión de participante ya comprobada en la base de datos: es el "principal"
 * que reciben los controladores con @AuthenticationPrincipal. Las operaciones del participante
 * parten siempre de aquí y nunca de un id que mande el cliente (RF21).
 */
public record ParticipanteSesion(Long participanteId, Long equipoId, Long competicionId,
                                 String resumenSesion) {
}
