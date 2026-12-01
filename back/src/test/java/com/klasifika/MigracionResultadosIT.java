package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.klasifika.config.LimpiezaFlywayTest;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spec 005, RF1: V6 crea RESULTADO y cambia la unicidad de usuario.nombre_usuario a una que no
 * distingue mayúsculas ni espacios de los extremos. Se migra a mano hasta V5, se insertan datos
 * "antiguos" y se termina de migrar. Al acabar la base queda en la última versión.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionResultadosIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;

    private Long org;
    private Long comp;

    /** Deja la base en V5 con una organización, un usuario y una competición con sus datos. */
    private void baseAntigua() {
        Flyway hastaV5 = Flyway.configure().configuration(flyway.getConfiguration()).target("5").load();
        hastaV5.clean();
        hastaV5.migrate();
        org = jdbc.queryForObject("SELECT id FROM organizacion WHERE nombre = 'Bonobo'", Long.class);
        jdbc.update("INSERT INTO usuario (organizacion_id, nombre_usuario, hash_contrasena, nombre_completo, rol)"
                + " VALUES (?, 'brais', 'x', 'Brais', 'MONITOR')", org);
        comp = jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento) VALUES (?,"
                + " 'San Granito 2027', '2027-06-19') RETURNING id", Long.class, org);
        jdbc.update("INSERT INTO categoria (competicion_id, nombre) VALUES (?, 'Mixta')", comp);
        jdbc.update("INSERT INTO prueba (competicion_id, tipo, numero) VALUES (?, 'VIA', 1)", comp);
        jdbc.update("INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden)"
                + " VALUES (?, 'BLOQUE', 'BLOQUE_INTENTO_1', 10, 1)", comp);
    }

    @Test
    void trasMigrarExisteResultadoConSuRestriccionUnica() {
        baseAntigua();
        flyway.migrate();

        assertThat(jdbc.queryForList("SELECT table_name FROM information_schema.tables"
                + " WHERE table_schema = 'public'", String.class)).contains("resultado");
        List<String> indices = jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE schemaname = 'public'",
                String.class);
        assertThat(indices).contains("uk_resultado_participante_prueba");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_constraint WHERE conname ="
                + " 'uk_resultado_participante_prueba'", Integer.class)).isEqualTo(1);
    }

    @Test
    void unaCompeticionConDatosCreadaAntesLosConservaTodos() {
        baseAntigua();

        flyway.migrate();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM competicion WHERE id = ?", Integer.class, comp))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM categoria WHERE competicion_id = ?",
                Integer.class, comp)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM prueba WHERE competicion_id = ?",
                Integer.class, comp)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT puntos FROM puntuacion WHERE competicion_id = ?",
                Integer.class, comp)).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT nombre_usuario FROM usuario WHERE nombre_completo = 'Brais'",
                String.class)).isEqualTo("brais");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resultado", Integer.class)).isZero();
    }

    @Test
    void dosUsuariosQueSoloSeDiferencianEnMayusculasOEspaciosChocanConElMismoIndice() {
        baseAntigua();
        flyway.migrate();
        jdbc.update("INSERT INTO usuario (organizacion_id, nombre_usuario, hash_contrasena, nombre_completo, rol)"
                + " VALUES (?, 'uxia', 'x', 'Uxía', 'MONITOR')", org);

        for (String repetido : new String[] {"Uxia ", "UXIA", " uxia"}) {
            DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                    () -> jdbc.update("INSERT INTO usuario (organizacion_id, nombre_usuario, hash_contrasena,"
                            + " nombre_completo, rol) VALUES (?, ?, 'x', 'Otra', 'MONITOR')",
                            org, repetido));
            // con JdbcTemplate no hay excepción de Hibernate: el nombre de la restricción va en el mensaje
            assertThat(e.getMessage()).contains("uk_usuario_nombre_usuario");
        }
    }
}
