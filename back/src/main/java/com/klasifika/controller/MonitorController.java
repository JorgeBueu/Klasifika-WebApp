package com.klasifika.controller;

import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.ContrasenaRequest;
import com.klasifika.dto.MonitorDto;
import com.klasifika.dto.MonitorRequest;
import com.klasifika.service.MonitorService;
import java.util.List;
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

/** Gestión de monitores por el organizador (spec 005, RF2 a RF4). */
@RestController
@RequestMapping("/api/monitores")
public class MonitorController {

    private final MonitorService monitores;

    public MonitorController(MonitorService monitores) {
        this.monitores = monitores;
    }

    @GetMapping
    public List<MonitorDto> listar(@AuthenticationPrincipal Jwt jwt) {
        return monitores.listar(UsuarioToken.organizacionId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MonitorDto crear(@AuthenticationPrincipal Jwt jwt, @RequestBody MonitorRequest req) {
        return monitores.crear(UsuarioToken.organizacionId(jwt), req);
    }

    @PutMapping("/{monitorId}/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarContrasena(@AuthenticationPrincipal Jwt jwt, @PathVariable Long monitorId,
                                  @RequestBody ContrasenaRequest req) {
        monitores.cambiarContrasena(UsuarioToken.organizacionId(jwt), monitorId, req);
    }

    @DeleteMapping("/{monitorId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long monitorId) {
        monitores.eliminar(UsuarioToken.organizacionId(jwt), monitorId);
    }
}
