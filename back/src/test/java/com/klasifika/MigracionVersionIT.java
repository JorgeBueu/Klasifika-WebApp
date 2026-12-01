package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.service.CodigoPublico;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** RF20: la columna competicion.version que crea V4__version_competicion.sql. */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionVersionIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;

    private long nuevaCompeticion() {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        long org = jdbc.queryForObject(
                "INSERT INTO organizacion (nombre) VALUES (?) RETURNING id", Long.class, "org-" + sufijo);
        // sin indicar version: tiene que valer 0 por defecto
        return jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento, codigo_publico)"
                + " VALUES (?, 'San Granito 2027', '2027-06-19', ?) RETURNING id", Long.class, org,
                CodigoPublico.nuevo());
    }

    @Test
    void laColumnaVersionExisteEsObligatoriaYVale0PorDefecto() {
        assertThat(jdbc.queryForObject("""
                SELECT is_nullable FROM information_schema.columns
                WHERE table_name = 'competicion' AND column_name = 'version'""", String.class))
                .isEqualTo("NO");
        long competicion = nuevaCompeticion();
        assertThat(jdbc.queryForObject("SELECT version FROM competicion WHERE id = ?", Integer.class,
                competicion)).isZero();
    }

    @Test
    void ckCompeticionVersionRechazaUnValorNegativo() {
        long competicion = nuevaCompeticion();
        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE competicion SET version = -1 WHERE id = ?", competicion));
        assertThat(e.getMessage()).contains("ck_competicion_version");
    }

    @Test
    void volverAMigrarNoEjecutaNinguna() {
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }
}
