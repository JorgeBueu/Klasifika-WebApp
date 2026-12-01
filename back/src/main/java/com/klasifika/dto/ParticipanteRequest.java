package com.klasifika.dto;

/** Corrección de nombre y talla (del propio participante o del organizador). Talla null o "" = sin talla. */
public record ParticipanteRequest(String nombre, String tallaCamiseta) {
}
