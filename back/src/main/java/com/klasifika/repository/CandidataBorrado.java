package com.klasifika.repository;

import java.time.Instant;

/** Spec 012, B5: una competición FINALIZADA sin borrado; el plazo lo decide PlazoBorrado. */
public record CandidataBorrado(Long id, Instant fechaFin) {
}
