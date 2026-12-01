package com.klasifika.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * 403: sabemos quién eres, pero tu rol no permite esta operación (RF11). La excepción es
 * /api/participante/**: allí un JWT de organizador no es una sesión de participante, y se
 * responde 401 SESION_NO_VALIDA (RF32).
 */
@Component
public class RespuestaNoAutorizado implements AccessDeniedHandler {

    private final ObjectMapper json;

    public RespuestaNoAutorizado(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException e) throws IOException {
        boolean areaDelParticipante = request.getRequestURI().startsWith("/api/participante/");
        response.setStatus(areaDelParticipante ? HttpServletResponse.SC_UNAUTHORIZED
                : HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), new ErrorRespuesta(List.of(
                areaDelParticipante ? CodigoError.SESION_NO_VALIDA : CodigoError.NO_AUTORIZADO)));
    }
}
