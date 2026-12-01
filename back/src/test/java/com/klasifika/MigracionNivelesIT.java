package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.klasifika.config.LimpiezaFlywayTest;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spec 004, RF15 y RF16: V5 renombra BLOQUE_INTENTO_3_O_MAS a BLOQUE_INTENTO_3 sin tocar puntos ni
 * órdenes y añade dos CHECK. Se migra a mano hasta V4, se insertan los datos "antiguos" y se
 * termina de migrar. Al acabar la base queda en la última versión (como hace LimpiezaFlywayTest).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionNivelesIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    private Long competicionAntigua() {
        Flyway hastaV4 = Flyway.configure().configuration(flyway.getConfiguration()).target("4").load();
        hastaV4.clean();
        hastaV4.migrate();

        Long org = jdbc.queryForObject("SELECT id FROM organizacion WHERE nombre = 'Bonobo'", Long.class);
        Long comp = jdbc.queryForObject(
                "INSERT INTO competicion (organizacion_id, nombre, fecha_evento) VALUES (?, 'San Granito 2027',"
                        + " '2027-06-19') RETURNING id", Long.class, org);
        Object[][] filas = {
                {"BLOQUE", "BLOQUE_INTENTO_1", 10, 1}, {"BLOQUE", "BLOQUE_INTENTO_2", 8, 2},
                {"BLOQUE", "BLOQUE_INTENTO_3_O_MAS", 5, 3}, {"VIA", "VIA_ZONA_1", 5, 1},
                {"VIA", "VIA_ZONA_2", 10, 2}, {"VIA", "VIA_ZONA_3", 20, 3}, {"VIA", "VIA_SIN_ZONA", 0, 4}};
        for (Object[] f : filas) {
            jdbc.update("INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden)"
                    + " VALUES (?, ?, ?, ?, ?)", comp, f[0], f[1], f[2], f[3]);
        }
        return comp;
    }

    @Test
    void lasSieteFilasAntiguasQuedanConLasClavesNuevasYLosMismosPuntosYOrdenes() {
        Long comp = competicionAntigua();

        int ejecutadas = flyway.migrate().migrationsExecuted;

        // Desde V4 se ejecutan V5 y las posteriores (V6 de la spec 005...), así que no se cuenta una sola
        assertThat(ejecutadas).isGreaterThanOrEqualTo(1);
        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT etiqueta, puntos, orden FROM puntuacion WHERE competicion_id = ?"
                        + " ORDER BY tipo_prueba, orden", comp);
        assertThat(filas).extracting(f -> f.get("etiqueta")).containsExactly(
                "BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2", "BLOQUE_INTENTO_3",
                "VIA_ZONA_1", "VIA_ZONA_2", "VIA_ZONA_3", "VIA_SIN_ZONA");
        assertThat(filas).extracting(f -> f.get("puntos")).containsExactly(10, 8, 5, 5, 10, 20, 0);
        assertThat(filas).extracting(f -> f.get("orden")).containsExactly(1, 2, 3, 1, 2, 3, 4);
    }

    @Test
    void laCheckDeEtiquetaYLaDeOrdenRechazanLoQueNoEsUnNivel() {
        Long comp = competicionAntigua();
        flyway.migrate();

        for (String mala : new String[] {"BLOQUE_INTENTO_6", "BLOQUE_INTENTO_3_O_MAS"}) {
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden)"
                            + " VALUES (?, 'BLOQUE', ?, 1, 1)", comp, mala));
        }
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden)"
                        + " VALUES (?, 'BLOQUE', 'BLOQUE_INTENTO_4', 1, 7)", comp));
        // y una clave nueva válida con orden válido sí entra
        jdbc.update("INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden)"
                + " VALUES (?, 'BLOQUE', 'BLOQUE_INTENTO_4', 1, 4)", comp);
    }

    @Test
    void volverAMigrarNoEjecutaNada() {
        competicionAntigua();
        flyway.migrate();

        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }
}
