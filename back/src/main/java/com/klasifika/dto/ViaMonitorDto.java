package com.klasifika.dto;

/** Una vía con su monitor (monitorId y monitorNombre son null si no tiene). */
public record ViaMonitorDto(Long pruebaId, int numero, Long monitorId, String monitorNombre) {
}
