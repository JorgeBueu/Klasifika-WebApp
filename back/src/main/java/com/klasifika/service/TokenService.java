package com.klasifika.service;

import com.klasifika.dto.LoginResponse;
import com.klasifika.entity.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final Duration duracion;

    public TokenService(JwtEncoder encoder, @Value("${klasifika.jwt.duracion}") Duration duracion) {
        this.encoder = encoder;
        this.duracion = duracion;
    }

    public LoginResponse generar(Usuario u) {
        // Los JWT guardan los instantes en segundos; se trunca para que expiraEn coincida con el claim exp
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expira = ahora.plus(duracion);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(u.getId()))
                .claim("organizacion_id", u.getOrganizacion().getId())
                .claim("rol", u.getRol().name())
                .claim("nombre_usuario", u.getNombreUsuario())
                .issuedAt(ahora)
                .expiresAt(expira)
                .build();
        String token = encoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, expira, u.getNombreCompleto(), u.getRol().name());
    }
}
