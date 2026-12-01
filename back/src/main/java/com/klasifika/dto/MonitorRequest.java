package com.klasifika.dto;

/** Alta de un monitor (spec 005, RF2). */
public record MonitorRequest(String nombreUsuario, String nombreCompleto, String contrasena) {
}
