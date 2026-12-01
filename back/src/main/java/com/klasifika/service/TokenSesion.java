package com.klasifika.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Token de sesión del participante (D4, RF20): 32 bytes aleatorios (256 bits) en Base64URL, y
 * su resumen SHA-256 en hexadecimal, que es lo único que se guarda. El resumen es determinista
 * (el mismo token da siempre el mismo) para poder buscar la sesión con WHERE hash = ?.
 * Nunca escribe un token en un mensaje de error ni en el registro.
 */
@Component
public class TokenSesion {

    private static final Pattern FORMATO = Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private final SecureRandom azar = new SecureRandom();

    /** El token en claro (solo para devolverlo una vez al cliente) y su resumen (para guardar). */
    public record Generado(String claro, String resumen) {
        @Override
        public String toString() {
            return "Generado[claro=****, resumen=" + resumen + "]";
        }
    }

    public Generado generar() {
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        String claro = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new Generado(claro, resumen(claro));
    }

    /** SHA-256 en hexadecimal minúscula (64 caracteres). */
    public String resumen(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);   // no ocurre en la JVM
        }
    }

    /** Descarta sin consultar la base de datos lo que no puede ser un token nuestro. */
    public boolean formatoValido(String token) {
        return token != null && FORMATO.matcher(token).matches();
    }
}
