package com.klasifika.repository;

/** Cifra agrupada por competición (por ejemplo, cuántos equipos tiene cada una). */
public record Recuento(Long competicionId, long total) {
}
