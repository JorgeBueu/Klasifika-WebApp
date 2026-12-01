package com.klasifika.controller;

import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.CompeticionMonitorDto;
import com.klasifika.dto.EquipoBuscadoDto;
import com.klasifika.dto.RegistroPruebaDto;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.service.ResultadosMonitorService;
import java.util.List;
import org.springframework.http.HttpStatus;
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

/**
 * Lo que hace el monitor con sus vías (spec 005, RF24 a RF29). SecurityConfig exige el rol MONITOR
 * en /api/monitor/**. El monitor es siempre el del token ("sub"), nunca un id de la petición.
 */
@RestController
@RequestMapping("/api/monitor")
public class MonitorAreaController {

    private final ResultadosMonitorService monitor;

    public MonitorAreaController(ResultadosMonitorService monitor) {
        this.monitor = monitor;
    }

    @GetMapping("/competiciones")
    public List<CompeticionMonitorDto> competiciones(@AuthenticationPrincipal Jwt jwt) {
        return monitor.competiciones(UsuarioToken.organizacionId(jwt), UsuarioToken.usuarioId(jwt));
    }

    @GetMapping("/competiciones/{id}/vias/{pruebaId}/busqueda")
    public List<EquipoBuscadoDto> buscar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @PathVariable Long pruebaId,
                                         @RequestParam(defaultValue = "") String texto) {
        return monitor.buscar(UsuarioToken.organizacionId(jwt), UsuarioToken.usuarioId(jwt), id, pruebaId, texto);
    }

    @GetMapping("/competiciones/{id}/vias/{pruebaId}/equipos/{equipoId}")
    public RegistroPruebaDto prueba(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @PathVariable Long pruebaId, @PathVariable Long equipoId) {
        return monitor.prueba(UsuarioToken.organizacionId(jwt), UsuarioToken.usuarioId(jwt), id, pruebaId,
                equipoId);
    }

    @PutMapping("/competiciones/{id}/vias/{pruebaId}/resultados")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long pruebaId,
                          @RequestBody(required = false) ResultadosRequest req) {
        monitor.registrar(UsuarioToken.organizacionId(jwt), UsuarioToken.usuarioId(jwt), id, pruebaId, req);
    }

    @DeleteMapping("/competiciones/{id}/vias/{pruebaId}/participantes/{participanteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long pruebaId,
                       @PathVariable Long participanteId) {
        monitor.borrar(UsuarioToken.organizacionId(jwt), UsuarioToken.usuarioId(jwt), id, pruebaId,
                participanteId);
    }
}
