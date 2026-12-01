package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.service.BorradoDatosService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spec 012, T2 (RF6, RF8; D11, D13, D26, D27): lo que el borrado escribe en el registro, que nunca
 * lleva datos personales (ni nombres de personas ni de equipos). El fallo se simula con un
 * <i>trigger</i> de PostgreSQL que rechaza los UPDATE de un participante con un mensaje que lleva un
 * nombre propio ("Lucía"): si ese texto saliera en el registro, el test lo vería. El trigger se borra
 * siempre en {@code @AfterEach}.
 */
@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class BorradoDatosRegistroIT {

    private static final Instant FIN = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");

    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private BorradoDatosService borrado;

    @AfterEach
    void limpiar() {
        jdbc.execute("DROP TRIGGER IF EXISTS trg_fallo_prueba_borrado ON participante");
        jdbc.execute("DROP FUNCTION IF EXISTS fallo_prueba_borrado()");
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    /** FINALIZADA con un equipo y sus integrantes, ya vencida en CIERRE. Devuelve el id y deja los participantes en la lista. */
    private Competicion finalizada(Organizacion org, String nombre, String equipo, List<String> personas,
                                   List<Participante> creados) {
        Competicion c = datos.crearCompeticion(org, nombre, DatosPrueba.fechaFutura(reloj));
        Categoria cat = datos.crearCategoria(c, "Mixta");
        Equipo e = datos.crearEquipoDirecto(c, cat, equipo, datos.codigoUnico());
        for (String p : personas) {
            creados.add(datos.crearParticipanteDirecto(e, p, "1234"));
        }
        datos.ponerEstado(c, EstadoCompeticion.FINALIZADA);
        datos.ponerFechaFin(c, FIN);
        return c;
    }

    private void ejecutar(Instant cuando) {
        reloj.fijar(cuando);
        borrado.ejecutarPendientes();
    }

    private Instant fechaBorrado(long competicionId) {
        java.sql.Timestamp fecha = jdbc.queryForObject(
                "SELECT fecha_borrado_datos FROM competicion WHERE id = ?", java.sql.Timestamp.class, competicionId);
        return fecha == null ? null : fecha.toInstant();
    }

    private List<String> nombres(long competicionId) {
        return jdbc.queryForList("SELECT p.nombre FROM participante p JOIN equipo e ON e.id = p.equipo_id "
                + "WHERE e.competicion_id = ? ORDER BY p.id", String.class, competicionId);
    }

    @Test
    void laLineaDeInfoLlevaElIdYLasCifrasPeroNingunNombre(CapturedOutput salida) {
        reloj.fijar(FIN);
        Organizacion org = datos.crearOrganizacion("bonobo");
        Competicion c = finalizada(org, "San Granito", "Rocainómanas", List.of("Marta", "Lucía"), new java.util.ArrayList<>());

        ejecutar(CIERRE);

        assertThat(salida.getAll())
                .contains("Borrado de datos persoais: competición " + c.getId() + ", 2 participantes, 1 inscricións")
                .doesNotContain("Marta")
                .doesNotContain("Lucía")
                .doesNotContain("Rocainómanas");
    }

    @Test
    void siUnaCompeticionFallaQuedaIntactaLaOtraSeBorraYElErrorNoLlevaElMensaje(CapturedOutput salida) {
        reloj.fijar(FIN);
        Organizacion org = datos.crearOrganizacion("bonobo");
        List<Participante> deLaBuena = new java.util.ArrayList<>();
        List<Participante> deLaMala = new java.util.ArrayList<>();
        Competicion buena = finalizada(org, "Copa Bueu", "Rocainómanas", List.of("Marta", "Paula"), deLaBuena);
        Competicion mala = finalizada(org, "Copa Cangas", "Os do Morrazo", List.of("Carme", "Antía"), deLaMala);
        // el trigger rechaza cualquier UPDATE de la primera persona de la competición "mala"
        long idFallo = deLaMala.get(0).getId();
        jdbc.execute("CREATE FUNCTION fallo_prueba_borrado() RETURNS trigger AS $$ "
                + "BEGIN RAISE EXCEPTION 'Lucía'; END $$ LANGUAGE plpgsql");
        jdbc.execute("CREATE TRIGGER trg_fallo_prueba_borrado BEFORE UPDATE ON participante FOR EACH ROW "
                + "WHEN (OLD.id = " + idFallo + ") EXECUTE FUNCTION fallo_prueba_borrado()");

        ejecutar(CIERRE);

        // todo o nada: la que falla no cambia nada
        assertThat(nombres(mala.getId())).containsExactly("Carme", "Antía");
        assertThat(fechaBorrado(mala.getId())).isNull();
        // y la otra, en la misma ejecución, sí
        assertThat(nombres(buena.getId())).containsExactly("Integrante 1", "Integrante 2");
        assertThat(fechaBorrado(buena.getId())).isEqualTo(CIERRE);
        // el registro: una línea de error con el id y el tipo, sin el mensaje de PostgreSQL ni la traza
        assertThat(salida.getAll())
                .contains("Fallou o borrado de datos persoais da competición " + mala.getId())
                .contains("SQLState=P0001")
                .contains("PSQLException")
                .doesNotContain("Lucía")
                .doesNotContain("Carme")
                .doesNotContain("Antía")
                .doesNotContain("Marta")
                .doesNotContain("Os do Morrazo")
                .doesNotContain("Rocainómanas");
        assertThat(salida.getAll()).contains("Borrado de datos persoais: competición " + buena.getId());
    }

    @Test
    void unaCompeticionQueFallabaSeBorraEnLaSiguienteEjecucionCuandoYaNoFalla() {
        reloj.fijar(FIN);
        Organizacion org = datos.crearOrganizacion("bonobo");
        List<Participante> creados = new java.util.ArrayList<>();
        Competicion c = finalizada(org, "Copa Bueu", "Rocainómanas", List.of("Marta", "Paula"), creados);
        jdbc.execute("CREATE FUNCTION fallo_prueba_borrado() RETURNS trigger AS $$ "
                + "BEGIN RAISE EXCEPTION 'Lucía'; END $$ LANGUAGE plpgsql");
        jdbc.execute("CREATE TRIGGER trg_fallo_prueba_borrado BEFORE UPDATE ON participante FOR EACH ROW "
                + "WHEN (OLD.id = " + creados.get(0).getId() + ") EXECUTE FUNCTION fallo_prueba_borrado()");
        ejecutar(CIERRE);
        assertThat(fechaBorrado(c.getId())).isNull();

        jdbc.execute("DROP TRIGGER trg_fallo_prueba_borrado ON participante");
        ejecutar(CIERRE.plusSeconds(3600));

        assertThat(fechaBorrado(c.getId())).isNotNull();
        assertThat(nombres(c.getId())).containsExactly("Integrante 1", "Integrante 2");
    }
}
