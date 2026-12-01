package com.klasifika.dto;

import java.time.LocalDate;

public record CrearCompeticionRequest(String nombre, LocalDate fechaEvento) {
}
