package com.klasifika.config;

import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.SesionEncontrada;
import com.klasifika.service.PlazoLectura;
import com.klasifika.service.TokenSesion;
import java.time.Clock;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;

/**
 * Autentica un token de sesión de participante (D4): lo resume con SHA-256 y busca ese resumen
 * en PARTICIPANTE, en cada petición. Por eso una sesión se puede anular al instante (nueva
 * entrada en otro móvil, restablecer PIN, eliminar, finalizar), cosa que un JWT no permite.
 * No es un bean a propósito: SecurityConfig lo crea a mano para que Spring Boot no lo registre
 * como AuthenticationManager global.
 */
public class SesionParticipanteProvider implements AuthenticationProvider {

    private final TokenSesion tokens;
    private final ParticipanteRepository participantes;
    private final Clock reloj;

    public SesionParticipanteProvider(TokenSesion tokens, ParticipanteRepository participantes, Clock reloj) {
        this.tokens = tokens;
        this.participantes = participantes;
        this.reloj = reloj;
    }

    @Override
    public Authentication authenticate(Authentication autenticacion) {
        String token = ((BearerTokenAuthenticationToken) autenticacion).getToken();
        if (!tokens.formatoValido(token)) {
            throw new InvalidBearerTokenException("Sesión no válida");
        }
        String resumen = tokens.resumen(token);
        SesionEncontrada sesion = participantes.buscarSesion(resumen)
                .orElseThrow(() -> new InvalidBearerTokenException("Sesión no válida"));
        // Spec 010 (RF17, P2): en FINALIZADA la sesión solo deja de valer pasado el periodo de solo
        // lectura (o sin fecha_fin, D57). Dentro del periodo pasa y cada servicio decide: leer sí, escribir no.
        if (sesion.estadoCompeticion() == EstadoCompeticion.FINALIZADA
                && !PlazoLectura.vigente(sesion.estadoCompeticion(), sesion.fechaFin(), reloj.instant())) {
            throw new SesionFinalizadaException();
        }
        return new SesionParticipanteAuthentication(new ParticipanteSesion(
                sesion.participanteId(), sesion.equipoId(), sesion.competicionId(), resumen));
    }

    @Override
    public boolean supports(Class<?> tipo) {
        return BearerTokenAuthenticationToken.class.isAssignableFrom(tipo);
    }
}
