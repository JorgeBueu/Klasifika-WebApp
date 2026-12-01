package com.klasifika.controller;

import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.ClasificacionDto;
import com.klasifika.dto.EquipoBuscadoDto;
import com.klasifika.dto.FichaEquipoDto;
import com.klasifika.dto.RegistroPruebaDto;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.service.ResultadosOrganizadorService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Apartado "Resultados" del organizador (spec 005, RF31, RF32). Está bajo /api/competiciones/**,
 * que ya exige el rol ORGANIZADOR (un monitor recibe NO_AUTORIZADO).
 */
@RestController
@RequestMapping("/api/competiciones/{id}/resultados")
public class ResultadosOrganizadorController {

    private final ResultadosOrganizadorService resultados;

    public ResultadosOrganizadorController(ResultadosOrganizadorService resultados) {
        this.resultados = resultados;
    }

    @GetMapping("/busqueda")
    public List<EquipoBuscadoDto> buscar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @RequestParam(defaultValue = "") String texto) {
        return resultados.buscar(UsuarioToken.organizacionId(jwt), id, texto);
    }

    /** Spec 009, RF1 a RF5: la clasificación de todas las categorías (EN_CURSO y FINALIZADA). */
    @GetMapping("/clasificacion")
    public ClasificacionDto clasificacion(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return resultados.clasificacion(UsuarioToken.organizacionId(jwt), id);
    }

    /**
     * Spec 009, RF15 (T-7): canal en directo (SSE). Sin "produces": si falla una comprobación, la
     * respuesta es el JSON de errores de siempre; si todo va bien, SseEmitter responde
     * text/event-stream. Las cabeceras evitan que Nginx o el proxy de desarrollo guarden los
     * eventos en un búfer.
     */
    @GetMapping("/directo")
    public ResponseEntity<SseEmitter> directo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        SseEmitter emisor = resultados.abrirDirecto(UsuarioToken.organizacionId(jwt), id, jwt.getExpiresAt());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache, no-transform")
                .header("X-Accel-Buffering", "no")
                .body(emisor);
    }

    @GetMapping("/equipos/{equipoId}")
    public FichaEquipoDto ficha(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                @PathVariable Long equipoId) {
        return resultados.ficha(UsuarioToken.organizacionId(jwt), id, equipoId);
    }

    @GetMapping("/pruebas/{pruebaId}/equipos/{equipoId}")
    public RegistroPruebaDto prueba(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @PathVariable Long pruebaId, @PathVariable Long equipoId) {
        return resultados.prueba(UsuarioToken.organizacionId(jwt), id, pruebaId, equipoId);
    }

    @PutMapping("/pruebas/{pruebaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long pruebaId,
                          @RequestBody(required = false) ResultadosRequest req) {
        resultados.registrar(UsuarioToken.organizacionId(jwt), UsuarioToken.usuarioId(jwt), id, pruebaId, req);
    }

    @DeleteMapping("/pruebas/{pruebaId}/participantes/{participanteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long pruebaId,
                       @PathVariable Long participanteId) {
        resultados.borrar(UsuarioToken.organizacionId(jwt), id, pruebaId, participanteId);
    }
}
