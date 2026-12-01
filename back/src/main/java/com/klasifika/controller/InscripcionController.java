package com.klasifika.controller;

import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.EquipoDto;
import com.klasifika.dto.EquipoRequest;
import com.klasifika.dto.ListaEquiposDto;
import com.klasifika.dto.ParticipanteOrgDto;
import com.klasifika.dto.ParticipanteRequest;
import com.klasifika.dto.PinTemporalDto;
import com.klasifika.dto.RecuentoResultadosDto;
import com.klasifika.service.InscripcionService;
import com.klasifika.service.ReintentoCodigoEquipo;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Equipos del organizador. Está bajo /api/competiciones/**, que ya exige el rol ORGANIZADOR. */
@RestController
@RequestMapping("/api/competiciones/{id}/equipos")
public class InscripcionController {

    private final InscripcionService inscripcion;
    private final ReintentoCodigoEquipo reintento;

    public InscripcionController(InscripcionService inscripcion, ReintentoCodigoEquipo reintento) {
        this.inscripcion = inscripcion;
        this.reintento = reintento;
    }

    @GetMapping
    public ListaEquiposDto listar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return inscripcion.listar(UsuarioToken.organizacionId(jwt), id);
    }

    /** Las operaciones que generan un código van envueltas en el reintento de la colisión (D2). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EquipoDto crear(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                           @RequestBody EquipoRequest req) {
        Long orgId = UsuarioToken.organizacionId(jwt);
        return reintento.ejecutar(() -> inscripcion.crearEquipo(orgId, id, req));
    }

    @PutMapping("/{equipoId}")
    public EquipoDto editar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                            @PathVariable Long equipoId, @RequestBody EquipoRequest req) {
        return inscripcion.editarEquipo(UsuarioToken.organizacionId(jwt), id, equipoId, req);
    }

    @DeleteMapping("/{equipoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                         @PathVariable Long equipoId) {
        inscripcion.eliminarEquipo(UsuarioToken.organizacionId(jwt), id, equipoId);
    }

    @PostMapping("/{equipoId}/codigo")
    public EquipoDto cambiarCodigo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @PathVariable Long equipoId) {
        Long orgId = UsuarioToken.organizacionId(jwt);
        return reintento.ejecutar(() -> inscripcion.cambiarCodigo(orgId, id, equipoId));
    }

    @PutMapping("/{equipoId}/participantes/{participanteId}")
    public ParticipanteOrgDto editarParticipante(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                 @PathVariable Long equipoId,
                                                 @PathVariable Long participanteId,
                                                 @RequestBody ParticipanteRequest req) {
        return inscripcion.editarParticipante(UsuarioToken.organizacionId(jwt), id, equipoId,
                participanteId, req);
    }

    @DeleteMapping("/{equipoId}/participantes/{participanteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarParticipante(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                     @PathVariable Long equipoId, @PathVariable Long participanteId) {
        inscripcion.eliminarParticipante(UsuarioToken.organizacionId(jwt), id, equipoId, participanteId);
    }

    /** Cuántos resultados se borrarán al eliminar el equipo (RF35); se pide justo antes de confirmar. */
    @GetMapping("/{equipoId}/recuento-resultados")
    public RecuentoResultadosDto recuentoEquipo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                @PathVariable Long equipoId) {
        return inscripcion.recuentoEquipo(UsuarioToken.organizacionId(jwt), id, equipoId);
    }

    /** Igual para una persona (RF35). */
    @GetMapping("/{equipoId}/participantes/{participanteId}/recuento-resultados")
    public RecuentoResultadosDto recuentoParticipante(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                      @PathVariable Long equipoId,
                                                      @PathVariable Long participanteId) {
        return inscripcion.recuentoParticipante(UsuarioToken.organizacionId(jwt), id, equipoId, participanteId);
    }

    /** Devuelve el PIN temporal: es la única respuesta del servidor donde sale un PIN (RF40). */
    @PostMapping("/{equipoId}/participantes/{participanteId}/restablecer-pin")
    public PinTemporalDto restablecerPin(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @PathVariable Long equipoId, @PathVariable Long participanteId) {
        return inscripcion.restablecerPin(UsuarioToken.organizacionId(jwt), id, equipoId, participanteId);
    }
}
