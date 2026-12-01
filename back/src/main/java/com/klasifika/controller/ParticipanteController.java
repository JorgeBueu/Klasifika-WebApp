package com.klasifika.controller;

import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.BienvenidaDto;
import com.klasifika.dto.ParticipanteRequest;
import com.klasifika.service.ParticipanteService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Área del participante. Exige una sesión de participante (SecurityConfig). No hay ningún id en
 * las rutas: siempre se actúa sobre el participante de la sesión (RF21).
 */
@RestController
@RequestMapping("/api/participante")
public class ParticipanteController {

    private final ParticipanteService participante;

    public ParticipanteController(ParticipanteService participante) {
        this.participante = participante;
    }

    @GetMapping("/yo")
    public BienvenidaDto yo(@AuthenticationPrincipal ParticipanteSesion sesion) {
        return participante.bienvenida(sesion);
    }

    @PutMapping("/yo")
    public BienvenidaDto corregir(@AuthenticationPrincipal ParticipanteSesion sesion,
                                  @RequestBody ParticipanteRequest req) {
        return participante.corregirDatos(sesion, req);
    }
}
