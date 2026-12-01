package com.klasifika.controller;

import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.AsignacionRequest;
import com.klasifika.dto.ViaMonitorDto;
import com.klasifika.service.AsignacionService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vías de una competición y su monitor (spec 005, RF5 a RF8). */
@RestController
@RequestMapping("/api/competiciones/{id}/vias")
public class AsignacionController {

    private final AsignacionService asignacion;

    public AsignacionController(AsignacionService asignacion) {
        this.asignacion = asignacion;
    }

    @GetMapping
    public List<ViaMonitorDto> listar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return asignacion.listar(UsuarioToken.organizacionId(jwt), id);
    }

    @PutMapping("/{pruebaId}/monitor")
    public List<ViaMonitorDto> asignar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                       @PathVariable Long pruebaId, @RequestBody AsignacionRequest req) {
        return asignacion.asignar(UsuarioToken.organizacionId(jwt), id, pruebaId, req.monitorId());
    }
}
