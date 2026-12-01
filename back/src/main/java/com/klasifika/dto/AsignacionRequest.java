package com.klasifika.dto;

/** Monitor de una vía; monitorId null = dejar la vía sin monitor (spec 005, RF5). */
public record AsignacionRequest(Long monitorId) {
}
