package com.klasifika.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Genera códigos de equipo con aleatoriedad segura (SecureRandom). Es un bean propio para poder
 * sustituirlo en los tests y forzar una colisión de códigos.
 */
@Component
public class GeneradorCodigoEquipo {

    private final SecureRandom random = new SecureRandom();

    public String nuevo() {
        StringBuilder codigo = new StringBuilder(CodigoEquipo.LONGITUD);
        for (int i = 0; i < CodigoEquipo.LONGITUD; i++) {
            // nextInt(n) no tiene sesgo, a diferencia de nextInt() % n
            codigo.append(CodigoEquipo.ALFABETO.charAt(random.nextInt(CodigoEquipo.ALFABETO.length())));
        }
        return codigo.toString();
    }
}
