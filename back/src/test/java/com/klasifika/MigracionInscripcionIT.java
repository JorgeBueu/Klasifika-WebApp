package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.service.CodigoPublico;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** RF1, RF3, RF7, RF17: las tablas, índices y CHECK que crea V3__inscripcion.sql. */
@SpringBootTest
@ActiveProfiles("test")
@Import(LimpiezaFlywayTest.class)
class MigracionInscripcionIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;

    private long competicion;
    private long categoria;

    @BeforeEach
    void preparar() {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        long org = jdbc.queryForObject(
                "INSERT INTO organizacion (nombre) VALUES (?) RETURNING id", Long.class, "org-" + sufijo);
        competicion = jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento,"
                + " codigo_publico) VALUES (?, 'San Granito 2027', '2027-06-19', ?) RETURNING id", Long.class,
                org, CodigoPublico.nuevo());
        categoria = jdbc.queryForObject("INSERT INTO categoria (competicion_id, nombre)"
                + " VALUES (?, 'Mixta') RETURNING id", Long.class, competicion);
    }

    private long equipo(String nombre, String codigo) {
        return jdbc.queryForObject("INSERT INTO equipo (competicion_id, categoria_id, nombre, codigo)"
                + " VALUES (?, ?, ?, ?) RETURNING id", Long.class, competicion, categoria, nombre, codigo);
    }

    private String codigoLibre() {
        // 6 símbolos válidos del alfabeto, distintos en cada llamada
        String alfabeto = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder();
        UUID u = UUID.randomUUID();
        long bits = u.getMostSignificantBits() & Long.MAX_VALUE;
        for (int i = 0; i < 6; i++) {
            sb.append(alfabeto.charAt((int) (bits % alfabeto.length())));
            bits /= alfabeto.length();
        }
        return sb.toString();
    }

    private void participante(long equipo, String nombre, String talla) {
        jdbc.update("INSERT INTO participante (equipo_id, nombre, talla_camiseta, hash_pin)"
                + " VALUES (?, ?, ?, 'x')", equipo, nombre, talla);
    }

    @Test
    void existenLasTablasYSusRestricciones() {
        List<String> tablas = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);
        assertThat(tablas).contains("equipo", "participante");

        List<String> restricciones = jdbc.queryForList(
                "SELECT conname FROM pg_constraint", String.class);
        assertThat(restricciones).contains("uk_equipo_codigo", "ck_equipo_codigo",
                "ck_participante_talla", "uk_participante_hash_token_sesion");

        List<String> indices = jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public'", String.class);
        assertThat(indices).contains("uk_equipo_codigo", "uk_equipo_competicion_nombre",
                "uk_participante_equipo_nombre", "uk_participante_hash_token_sesion");
    }

    @Test
    void unCodigoRepetidoFallaAunqueSeaDeOtraCompeticion() {
        String codigo = codigoLibre();
        equipo("Rocainómanas", codigo);
        long otraComp = jdbc.queryForObject("INSERT INTO competicion (organizacion_id, nombre, fecha_evento, codigo_publico)"
                + " SELECT organizacion_id, 'Otra', '2027-07-01', ? FROM competicion WHERE id = ? RETURNING id",
                Long.class, CodigoPublico.nuevo(), competicion);
        long otraCat = jdbc.queryForObject("INSERT INTO categoria (competicion_id, nombre)"
                + " VALUES (?, 'Mixta') RETURNING id", Long.class, otraComp);

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO equipo (competicion_id, categoria_id, nombre, codigo) VALUES (?, ?, 'Croquis', ?)",
                otraComp, otraCat, codigo));
    }

    @Test
    void elCodigoConCeroOEnMinusculasFallaPorElCheck() {
        assertThrows(DataIntegrityViolationException.class, () -> equipo("A", "K7M4X0"));
        assertThrows(DataIntegrityViolationException.class, () -> equipo("B", "k7m4xq"));
        assertThrows(DataIntegrityViolationException.class, () -> equipo("C", "K7M4X"));
        assertDoesNotThrow(() -> equipo("D", "K7M4XQ"));
        jdbc.update("DELETE FROM equipo WHERE codigo = 'K7M4XQ'");
    }

    @Test
    void elNombreDeEquipoSeCompruebaSinMayusculasNiEspaciosDeLosExtremos() {
        equipo("Rocainómanas", codigoLibre());
        assertThrows(DataIntegrityViolationException.class, () -> equipo(" rocainómanas ", codigoLibre()));
        assertDoesNotThrow(() -> equipo("Rocainomanas", codigoLibre()));
    }

    @Test
    void laTallaSoloAdmiteLasSeisTallasONulo() {
        long eq = equipo("Rocainómanas", codigoLibre());
        assertThrows(DataIntegrityViolationException.class, () -> participante(eq, "A", "XXXL"));
        assertThrows(DataIntegrityViolationException.class, () -> participante(eq, "B", "m"));
        assertDoesNotThrow(() -> participante(eq, "C", null));
        assertDoesNotThrow(() -> participante(eq, "D", "M"));
    }

    @Test
    void elNombreDeParticipanteEsUnicoEnElEquipoPeroNoEntreEquipos() {
        long uno = equipo("Rocainómanas", codigoLibre());
        long dos = equipo("Croquis", codigoLibre());
        participante(uno, "Lucía", null);
        assertThrows(DataIntegrityViolationException.class, () -> participante(uno, " lucía", null));
        assertDoesNotThrow(() -> participante(dos, "Lucía", null));
    }

    @Test
    void losContadoresDelPinTienenLimites() {
        long eq = equipo("Rocainómanas", codigoLibre());
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO participante (equipo_id, nombre, hash_pin, bloqueos_pin_seguidos)"
                        + " VALUES (?, 'A', 'x', 4)", eq));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO participante (equipo_id, nombre, hash_pin, intentos_pin_fallidos)"
                        + " VALUES (?, 'B', 'x', -1)", eq));
    }

    @Test
    void variosParticipantesSinSesionNoChocanPeroUnaSesionRepetidaSi() {
        long eq = equipo("Rocainómanas", codigoLibre());
        participante(eq, "Lucía", null);
        participante(eq, "Marta", null);   // los dos con hash_token_sesion NULL

        jdbc.update("UPDATE participante SET hash_token_sesion = ? WHERE nombre = 'Lucía' AND equipo_id = ?",
                "a".repeat(64), eq);
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE participante SET hash_token_sesion = ? WHERE nombre = 'Marta' AND equipo_id = ?",
                "a".repeat(64), eq));
    }

    @Test
    void volverAMigrarNoEjecutaNada() {
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }
}
