package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.test.context.ActiveProfiles;

/**
 * El validador de sesiones de participante lo crea SecurityConfig a mano. Si fuera un bean
 * AuthenticationProvider, Spring Boot lo registraría como AuthenticationManager global.
 */
@SpringBootTest
@ActiveProfiles("test")
class ProveedoresAutenticacionIT {

    @Autowired private ApplicationContext contexto;

    @Test
    void ningunProveedorDeAutenticacionEsUnBeanDelContexto() {
        assertThat(contexto.getBeansOfType(AuthenticationProvider.class)).isEmpty();
    }
}
