package com.klasifika.config;

import org.springframework.security.oauth2.jwt.Jwt;

/** Lee del token los datos del usuario autenticado. */
public final class UsuarioToken {

    private UsuarioToken() {
    }

    /**
     * Organización del usuario, tomada del token firmado y nunca de la petición: el cliente no
     * puede pedir datos de otra organización cambiando un parámetro (RF15).
     */
    public static Long organizacionId(Jwt jwt) {
        return ((Number) jwt.getClaim("organizacion_id")).longValue();
    }

    /** Id del usuario (monitor u organizador): es el "sub" del token, que firma el servidor al iniciar sesión. */
    public static Long usuarioId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
