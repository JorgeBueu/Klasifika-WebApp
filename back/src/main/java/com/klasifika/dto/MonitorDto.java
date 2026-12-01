package com.klasifika.dto;

/** Un monitor de la organización; nunca lleva la contraseña ni su resumen. */
public record MonitorDto(Long id, String nombreUsuario, String nombreCompleto) {
}
