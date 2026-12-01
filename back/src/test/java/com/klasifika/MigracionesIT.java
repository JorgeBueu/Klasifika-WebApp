package com.klasifika;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.service.CodigoPublico;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** RF1, RF2 y RF3: el esquema que crea Flyway y los datos iniciales. */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionesIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    @Test
    void existenLasSeisTablas() {
        List<String> tablas = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);
        for (String t : List.of("organizacion", "usuario", "competicion", "categoria", "prueba", "puntuacion")) {
            assertTrue(tablas.contains(t), "Falta la tabla " + t);
        }
    }

    @Test
    void laTablaResultadoExisteDesdeLaV6() {
        List<String> tablas = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);
        assertTrue(tablas.contains("resultado"));
    }

    @Test
    void noExisteTiempoLlamadaSegundos() {
        Integer n = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.columns WHERE column_name = 'tiempo_llamada_segundos'",
                Integer.class);
        assertEquals(0, n);
    }

    @Test
    void existenLosIndicesYRestriccionesUnicas() {
        List<String> indices = jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public'", String.class);
        for (String i : List.of("uk_usuario_nombre_usuario", "uk_prueba_competicion_tipo_numero",
                "uk_puntuacion_competicion_etiqueta", "uk_competicion_organizacion_nombre",
                "uk_categoria_competicion_nombre")) {
            assertTrue(indices.contains(i), "Falta el índice " + i);
        }
    }

    @Test
    void existeElCheckDeRolYRechazaRolesDesconocidos() {
        Integer n = jdbc.queryForObject(
                "SELECT count(*) FROM pg_constraint WHERE conname = 'ck_usuario_rol'", Integer.class);
        assertEquals(1, n);
        Long org = jdbc.queryForObject("SELECT id FROM organizacion WHERE nombre = 'Bonobo'", Long.class);
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO usuario (organizacion_id, nombre_usuario, hash_contrasena, nombre_completo, rol)"
                        + " VALUES (?, 'rol-malo', 'x', 'x', 'ADMIN')", org));
    }

    @Test
    void existeLaOrganizacionBonoboYNingunUsuario() {
        // Desde T2 el arranque de la aplicación crea el organizador (InicializadorOrganizador), así que
        // se vuelve a migrar desde cero para comprobar que las migraciones por sí solas no crean usuarios.
        flyway.clean();
        flyway.migrate();
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM organizacion WHERE nombre = 'Bonobo'", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM usuario", Integer.class));
    }

    @Test
    void volverAMigrarNoEjecutaNadaYConservaLosDatos() {
        Long org = jdbc.queryForObject("SELECT id FROM organizacion WHERE nombre = 'Bonobo'", Long.class);
        Long comp = jdbc.queryForObject(
                "INSERT INTO competicion (organizacion_id, nombre, fecha_evento, codigo_publico)"
                        + " VALUES (?, 'San Granito 2027', '2027-06-19', ?) RETURNING id", Long.class, org,
                CodigoPublico.nuevo());
        jdbc.update("INSERT INTO categoria (competicion_id, nombre) VALUES (?, 'Mixta')", comp);
        jdbc.update("INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden)"
                + " VALUES (?, 'BLOQUE', 'BLOQUE_INTENTO_1', 10, 1)", comp);

        int ejecutadas = flyway.migrate().migrationsExecuted;

        assertEquals(0, ejecutadas);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM competicion WHERE id = ?", Integer.class, comp));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM categoria WHERE competicion_id = ?", Integer.class, comp));
        assertEquals(10, jdbc.queryForObject("SELECT puntos FROM puntuacion WHERE competicion_id = ?", Integer.class, comp));
    }
}
