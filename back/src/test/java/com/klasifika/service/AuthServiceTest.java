package com.klasifika.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.klasifika.dto.LoginRequest;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.UsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** RF7: con usuario inexistente se hace igualmente la comprobación BCrypt (sin medir tiempos). */
class AuthServiceTest {

    private UsuarioRepository usuarios;
    private PasswordEncoder encoder;
    private AuthService servicio;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("hash-ficticio");
        servicio = new AuthService(usuarios, encoder, mock(TokenService.class));
    }

    @Test
    void conUsuarioInexistenteLlamaAMatchesYLanzaCredencialesInvalidas() {
        when(usuarios.buscarPorNombreNormalizado("nadie")).thenReturn(Optional.empty());

        NegocioException e = assertThrows(NegocioException.class,
                () -> servicio.login(new LoginRequest("nadie", "clave")));

        verify(encoder, atLeastOnce()).matches(any(CharSequence.class), anyString());
        assertEquals(java.util.List.of(CodigoError.CREDENCIALES_INVALIDAS), e.getCodigos());
    }

    @Test
    void conNombreNuloTambienLlamaAMatches() {
        assertThrows(NegocioException.class, () -> servicio.login(new LoginRequest(null, "clave")));

        verify(encoder, atLeastOnce()).matches(any(CharSequence.class), anyString());
    }
}
