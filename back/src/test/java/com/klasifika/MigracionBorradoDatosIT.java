package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.service.CodigoPublico;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spec 012, B2 (RF8, RF20; D23, D34): V8 añade COMPETICION.fecha_borrado_datos con su restricción y
 * deja hash_pin sin NOT NULL. Se migra a mano hasta V7, se insertan datos "antiguos" y se termina de
 * migrar. Al acabar la base queda en la última versión.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionBorradoDatosIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;

    private long org;
    private long comp;
    private long equipo;

    private void baseAntigua() {
        Flyway hastaV7 = Flyway.configure().configuration(flyway.getConfiguration()).target("7").load();
        hastaV7.clean();
        hastaV7.migrate();
        org = jdbc.queryForObject("SELECT id FROM organizacion WHERE nombre = 'Bonobo'", Long.class);
        comp = jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento, codigo_publico)"
                + " VALUES (?, 'San Granito 2027', '2027-06-19', ?) RETURNING id", Long.class, org,
                CodigoPublico.nuevo());
        long categoria = jdbc.queryForObject("INSERT INTO categoria (competicion_id, nombre)"
                + " VALUES (?, 'Mixta') RETURNING id", Long.class, comp);
        equipo = jdbc.queryForObject("INSERT INTO equipo (competicion_id, categoria_id, nombre, codigo)"
                + " VALUES (?, ?, 'Rocainómanas', 'K7M4XQ') RETURNING id", Long.class, comp, categoria);
        jdbc.update("INSERT INTO participante (equipo_id, nombre, hash_pin, fecha_alta)"
                + " VALUES (?, 'Marta', 'hash-de-prueba', now())", equipo);
    }

    @Test
    void laColumnaExisteYEsNulaEnLasCompeticionesQueYaExistian() {
        baseAntigua();

        flyway.migrate();

        Integer columnas = jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_name = 'competicion' AND column_name = 'fecha_borrado_datos'", Integer.class);
        assertThat(columnas).isEqualTo(1);
        Integer conFecha = jdbc.queryForObject(
                "SELECT count(*) FROM competicion WHERE fecha_borrado_datos IS NOT NULL", Integer.class);
        assertThat(conFecha).isZero();
        // lo que había sigue ahí
        assertThat(jdbc.queryForObject("SELECT hash_pin FROM participante WHERE equipo_id = ?", String.class, equipo))
                .isEqualTo("hash-de-prueba");
    }

    @Test
    void hashPinAdmiteNull() {
        baseAntigua();
        flyway.migrate();

        jdbc.update("UPDATE participante SET hash_pin = NULL WHERE equipo_id = ?", equipo);

        assertThat(jdbc.queryForObject("SELECT hash_pin FROM participante WHERE equipo_id = ?", String.class, equipo))
                .isNull();
    }

    @Test
    void antesDeLaV8HashPinEraObligatorio() {
        baseAntigua();

        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE participante SET hash_pin = NULL WHERE equipo_id = ?", equipo));

        flyway.migrate();
    }

    @Test
    void laRestriccionRechazaUnaFechaDeBorradoEnUnaCompeticionQueNoEstaFinalizada() {
        baseAntigua();
        flyway.migrate();
        jdbc.update("UPDATE competicion SET estado = 'EN_CURSO' WHERE id = ?", comp);

        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE competicion SET fecha_borrado_datos = now() WHERE id = ?", comp));

        assertThat(e.getMessage()).contains("ck_competicion_borrado_finalizada");
    }

    @Test
    void laRestriccionAceptaUnaFechaDeBorradoEnUnaCompeticionFinalizada() {
        baseAntigua();
        flyway.migrate();
        jdbc.update("UPDATE competicion SET estado = 'FINALIZADA' WHERE id = ?", comp);

        jdbc.update("UPDATE competicion SET fecha_borrado_datos = now() WHERE id = ?", comp);

        assertThat(jdbc.queryForObject("SELECT fecha_borrado_datos IS NOT NULL FROM competicion WHERE id = ?",
                Boolean.class, comp)).isTrue();
    }
}
