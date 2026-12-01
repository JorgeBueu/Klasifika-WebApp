package com.klasifika.config;

import org.springframework.security.core.AuthenticationException;

/**
 * La sesión existe pero su competición está FINALIZADA (D8). Es una excepción propia para que
 * RespuestaNoAutenticado pueda decir SESION_FINALIZADA y no SESION_NO_VALIDA.
 */
public class SesionFinalizadaException extends AuthenticationException {

    public SesionFinalizadaException() {
        super("Competición finalizada");
    }
}
