package com.klasifika.controller;

import com.klasifika.dto.ClasificacionPublicaDto;
import com.klasifika.service.ClasificacionPublicaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Clasificación pública (spec 011). Está bajo /api/publica/**, que no exige credencial: el código de
 * la ruta es el acceso (12 caracteres, D35) y la cabecera Authorization ni se lee (RF32). El canal
 * en directo (SSE) va en la misma ruta base.
 */
@RestController
@RequestMapping("/api/publica")
public class ClasificacionPublicaController {

    private final ClasificacionPublicaService clasificacion;

    public ClasificacionPublicaController(ClasificacionPublicaService clasificacion) {
        this.clasificacion = clasificacion;
    }

    @GetMapping("/{codigo}/clasificacion")
    public ClasificacionPublicaDto clasificacion(@PathVariable String codigo) {
        return clasificacion.leer(codigo);
    }

    /**
     * Canal en directo (RF6). Sin {@code produces}: el cliente manda {@code Accept: text/event-stream,
     * application/json} y, si algo falla antes de abrir, la respuesta es el JSON de errores de siempre
     * (404, 410, 409 o 503); si todo va bien, SseEmitter responde text/event-stream. Las cabeceras
     * evitan que el navegador o Nginx guarden o retengan el flujo.
     */
    @GetMapping("/{codigo}/directo")
    public ResponseEntity<SseEmitter> directo(@PathVariable String codigo) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache, no-transform")
                .header("X-Accel-Buffering", "no")
                .body(clasificacion.abrirDirecto(codigo));
    }
}
