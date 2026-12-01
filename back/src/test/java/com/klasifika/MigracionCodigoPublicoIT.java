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
 * Spec 011, RF1 (P2): V7 añade COMPETICION.codigo_publico. Se migra a mano hasta V6, se insertan dos
 * competiciones "antiguas" y se termina de migrar: las dos reciben un código válido y distinto.
 * Después se comprueban las tres restricciones (NOT NULL, única y de formato). Al acabar la base
 * queda en la última versión.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionCodigoPublicoIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;

    private long org;
    private long comp1;
    private long comp2;

    private void baseAntigua() {
        Flyway hastaV6 = Flyway.configure().configuration(flyway.getConfiguration()).target("6").load();
        hastaV6.clean();
        hastaV6.migrate();
        org = jdbc.queryForObject("SELECT id FROM organizacion WHERE nombre = 'Bonobo'", Long.class);
        comp1 = jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento)"
                + " VALUES (?, 'San Granito 2027', '2027-06-19') RETURNING id", Long.class, org);
        comp2 = jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento)"
                + " VALUES (?, 'Bloque de iniciación', '2027-07-03') RETURNING id", Long.class, org);
    }

    private void insertar(String nombre, String codigo) {
        jdbc.update("INSERT INTO competicion (organizacion_id, nombre, fecha_evento, codigo_publico)"
                + " VALUES (?, ?, '2027-08-01', ?)", org, nombre, codigo);
    }

    @Test
    void lasCompeticionesQueYaExistianRecibenUnCodigoValidoYDistinto() {
        baseAntigua();

        flyway.migrate();

        String c1 = jdbc.queryForObject("SELECT codigo_publico FROM competicion WHERE id = ?", String.class, comp1);
        String c2 = jdbc.queryForObject("SELECT codigo_publico FROM competicion WHERE id = ?", String.class, comp2);
        assertThat(CodigoPublico.valido(c1)).isTrue();
        assertThat(CodigoPublico.valido(c2)).isTrue();
        assertThat(c1).isNotEqualTo(c2);
        // sus datos siguen ahí
        assertThat(jdbc.queryForObject("SELECT nombre FROM competicion WHERE id = ?", String.class, comp1))
                .isEqualTo("San Granito 2027");
    }

    @Test
    void sinCodigoNoSeInserta() {
        baseAntigua();
        flyway.migrate();

        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO competicion (organizacion_id, nombre, fecha_evento)"
                        + " VALUES (?, 'Sin código', '2027-08-01')", org));
        assertThat(e.getMessage()).contains("codigo_publico");
    }

    @Test
    void dosCodigosIgualesChocanConLaRestriccionUnica() {
        baseAntigua();
        flyway.migrate();
        String codigo = CodigoPublico.nuevo();
        insertar("Primera", codigo);

        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> insertar("Segunda", codigo));
        assertThat(e.getMessage()).contains("uk_competicion_codigo_publico");
    }

    @Test
    void unCodigoConFormatoMaloChocaConElCheck() {
        baseAntigua();
        flyway.migrate();

        for (String malo : new String[] {"abc", "K7M4XQ2ABCD0", "k7m4xq2abcde", "K7M4XQ2ABCD"}) {
            DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                    () -> insertar("Mala " + malo, malo));
            assertThat(e.getMessage()).contains("ck_competicion_codigo_publico");
        }
    }
}
