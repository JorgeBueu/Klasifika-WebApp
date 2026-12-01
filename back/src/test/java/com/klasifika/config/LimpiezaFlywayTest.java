package com.klasifika.config;

import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Solo para tests: antes de migrar vacía la base klasifika_test, de modo que cada ejecución
 * parte de una base vacía (y de paso prueba que V1 y V2 se aplican desde cero).
 * Las clases de test lo activan con @Import.
 */
@TestConfiguration
public class LimpiezaFlywayTest {

    @Bean
    FlywayMigrationStrategy limpiarYMigrar() {
        return flyway -> {
            flyway.clean();
            flyway.migrate();
        };
    }
}
