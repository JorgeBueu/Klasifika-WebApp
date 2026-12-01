package com.klasifika.config;

import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Resultado de autenticar una sesión de participante. Su única autoridad es ROLE_PARTICIPANTE,
 * así que /api/participante/** la admite y /api/competiciones/** (ORGANIZADOR) la rechaza con 403.
 */
public class SesionParticipanteAuthentication extends AbstractAuthenticationToken {

    private final ParticipanteSesion sesion;

    public SesionParticipanteAuthentication(ParticipanteSesion sesion) {
        super(List.of(new SimpleGrantedAuthority("ROLE_PARTICIPANTE")));
        this.sesion = sesion;
        setAuthenticated(true);
    }

    @Override
    public Object getPrincipal() {
        return sesion;
    }

    @Override
    public Object getCredentials() {
        return "";   // el token en claro no se conserva
    }
}
