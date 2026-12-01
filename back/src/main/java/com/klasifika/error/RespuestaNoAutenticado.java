package com.klasifika.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.SesionFinalizadaException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 401: no sabemos quién eres (sin token, caducado o manipulado) (RF10).
 * En /api/participante/** el código es SESION_NO_VALIDA, o SESION_FINALIZADA si la sesión solo ha
 * dejado de valer porque su competición terminó (RF20, RF29); en el resto, NO_AUTENTICADO.
 * Se escribe aquí el JSON a mano porque este código corre en el filtro de seguridad,
 * antes de llegar a los controladores, así que ManejadorErrores no lo ve.
 */
@Component
public class RespuestaNoAutenticado implements AuthenticationEntryPoint {

    private final ObjectMapper json;

    public RespuestaNoAutenticado(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException e) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), new ErrorRespuesta(List.of(codigo(request, e))));
    }

    private static String codigo(HttpServletRequest request, AuthenticationException e) {
        if (!request.getRequestURI().startsWith("/api/participante/")) {
            return CodigoError.NO_AUTENTICADO;
        }
        boolean finalizada = e instanceof SesionFinalizadaException
                || e.getCause() instanceof SesionFinalizadaException;
        return finalizada ? CodigoError.SESION_FINALIZADA : CodigoError.SESION_NO_VALIDA;
    }
}
