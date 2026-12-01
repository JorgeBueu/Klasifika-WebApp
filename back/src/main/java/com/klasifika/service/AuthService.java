package com.klasifika.service;

import com.klasifika.dto.LoginRequest;
import com.klasifika.dto.LoginResponse;
import com.klasifika.entity.Usuario;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    // Hash BCrypt ficticio, calculado una sola vez (BCrypt es lento a propósito)
    private final String hashFicticio;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, TokenService tokens) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.tokens = tokens;
        this.hashFicticio = encoder.encode("contrasena-ficticia");
    }

    // Transaccional porque generar() lee la organización del usuario (carga perezosa)
    // RF39: el usuario se busca sin distinguir mayúsculas ni espacios de los extremos; la contraseña, exacta.
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest req) {
        Usuario u = req.nombreUsuario() == null ? null
                : usuarios.buscarPorNombreNormalizado(req.nombreUsuario()).orElse(null);

        // Si el usuario no existe se comprueba igualmente la contraseña contra un hash ficticio:
        // BCrypt tarda, y sin esto responder "no existe" sería notablemente más rápido que
        // "contraseña mala", lo que delataría qué usuarios existen (canal lateral de tiempos).
        if (u == null) {
            encoder.matches(req.contrasena() == null ? "" : req.contrasena(), hashFicticio);
            throw new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.CREDENCIALES_INVALIDAS);
        }

        // Usuario inexistente, contraseña mala y cuenta inactiva lanzan EL MISMO error: así
        // quien intenta entrar no puede averiguar qué usuarios existen ni si una contraseña
        // era la correcta de una cuenta desactivada (RF7, RF8).
        if (u == null || req.contrasena() == null
                || !encoder.matches(req.contrasena(), u.getHashContrasena()) || !u.isActivo()) {
            throw new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.CREDENCIALES_INVALIDAS);
        }
        return tokens.generar(u);
    }
}
