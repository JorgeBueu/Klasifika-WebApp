package com.klasifika.dto;

import java.time.Instant;

public record LoginResponse(String token, Instant expiraEn, String nombreCompleto, String rol) {
}
