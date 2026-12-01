package com.klasifika.controller;

import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.ClasificacionParticipanteDto;
import com.klasifika.service.ClasificacionParticipanteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Clasificación del participante (spec 010). Está bajo /api/participante/**, que ya exige el rol
 * PARTICIPANTE: un JWT de organizador o de monitor recibe 403 NO_AUTORIZADO. Sin ningún id en la
 * ruta: se actúa siempre sobre la sesión (RF21 de la 002).
 */
@RestController
@RequestMapping("/api/participante")
public class ClasificacionParticipanteController {

    private final ClasificacionParticipanteService clasificacion;

    public ClasificacionParticipanteController(ClasificacionParticipanteService clasificacion) {
        this.clasificacion = clasificacion;
    }

    @GetMapping("/clasificacion")
    public ClasificacionParticipanteDto clasificacion(@AuthenticationPrincipal ParticipanteSesion sesion) {
        return clasificacion.leer(sesion);
    }

    /**
     * Canal en directo (SSE), spec 010, RF13. Sin "produces", como el del organizador: si falla una
     * comprobación la respuesta es el JSON de errores de siempre; si todo va bien, SseEmitter responde
     * text/event-stream. Las cabeceras evitan que Nginx o el proxy de desarrollo guarden los eventos.
     */
    @GetMapping("/directo")
    public ResponseEntity<SseEmitter> directo(@AuthenticationPrincipal ParticipanteSesion sesion) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache, no-transform")
                .header("X-Accel-Buffering", "no")
                .body(clasificacion.abrirDirecto(sesion));
    }
}
