package com.klasifika.controller;

import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.NivelRequest;
import com.klasifika.dto.ResultadosParticipanteDto;
import com.klasifika.service.ResultadosParticipanteService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Bloques, vías y puntos del participante (spec 005). Ninguna ruta lleva el id de un participante:
 * se actúa siempre sobre el de la sesión (RF16, RF17). Exige sesión de participante (SecurityConfig).
 */
@RestController
@RequestMapping("/api/participante/resultados")
public class ResultadosParticipanteController {

    private final ResultadosParticipanteService resultados;

    public ResultadosParticipanteController(ResultadosParticipanteService resultados) {
        this.resultados = resultados;
    }

    @GetMapping
    public ResultadosParticipanteDto consultar(@AuthenticationPrincipal ParticipanteSesion sesion) {
        return resultados.consultar(sesion);
    }

    @PutMapping("/{pruebaId}")
    public ResultadosParticipanteDto registrar(@AuthenticationPrincipal ParticipanteSesion sesion,
                                               @PathVariable Long pruebaId,
                                               @RequestBody(required = false) NivelRequest req) {
        return resultados.registrar(sesion, pruebaId, req);
    }

    @DeleteMapping("/{pruebaId}")
    public ResultadosParticipanteDto borrar(@AuthenticationPrincipal ParticipanteSesion sesion,
                                            @PathVariable Long pruebaId) {
        return resultados.borrar(sesion, pruebaId);
    }
}
