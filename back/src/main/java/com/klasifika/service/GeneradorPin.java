package com.klasifika.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Genera el PIN temporal de "Restablecer PIN" (D3, RF40): 4 cifras con aleatoriedad segura y
 * nunca uno de los PIN triviales (así el participante no puede quedarse con uno fácil de adivinar
 * ni siquiera de forma provisional).
 */
@Component
public class GeneradorPin {

    private final SecureRandom random = new SecureRandom();

    public String temporal() {
        String pin;
        do {
            // nextInt(10000) no tiene sesgo; "%04d" conserva los ceros a la izquierda ("0123")
            pin = String.format("%04d", random.nextInt(10_000));
        } while (ReglasPin.esTrivial(pin));
        return pin;
    }
}
