package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.CoordinadorBloqueo.Resultado;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.service.BorradoCompeticion;
import com.klasifika.service.BorradoDatosService;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.VisibilidadClasificacionService;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Spec 012, T2 (RF6, RF7; D12) con dos hilos reales contra PostgreSQL (mecánica en
 * {@link CoordinadorBloqueo}): el borrado toma el mismo bloqueo de fila que "Eliminar" y "Publicar
 * clasificación", así que no se pisan. Cada pareja se prueba en los dos órdenes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class BorradoDatosConcurrenciaIT {

    private static final Instant FIN = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private BorradoDatosService borrado;
    @Autowired private BorradoCompeticion borradoCompeticion;
    @Autowired private CompeticionService competicionService;
    @Autowired private VisibilidadClasificacionService visibilidad;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;

    private ExecutorService hilos;
    private CoordinadorBloqueo coordinador;
    private Organizacion org;
    private ClienteApi api;
    private long id;

    @BeforeEach
    void preparar() {
        hilos = Executors.newFixedThreadPool(2);
        coordinador = new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
        // lo que hayan dejado otros IT y ya esté vencido se borra ahora: así las cifras del test son las suyas
        reloj.fijar(CIERRE.plus(Duration.ofDays(3650)));
        borrado.ejecutarPendientes();
        reloj.fijar(FIN);
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        Competicion c = datos.crearCompeticion(org, "San Granito", DatosPrueba.fechaFutura(reloj));
        Categoria cat = datos.crearCategoria(c, "Mixta");
        Equipo e = datos.crearEquipoDirecto(c, cat, "Rocainómanas", datos.codigoUnico());
        datos.crearParticipanteDirecto(e, "Marta", "1234");
        datos.crearParticipanteDirecto(e, "Lucía", "1234");
        datos.ponerEstado(c, EstadoCompeticion.FINALIZADA);
        datos.ponerFechaFin(c, FIN);
        id = c.getId();
        reloj.fijar(CIERRE);   // ya le toca el borrado
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    private int contar(String tabla, String columna, long valor) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where " + columna + " = ?",
                Integer.class, valor);
    }

    private Instant fechaBorrado() {
        java.sql.Timestamp fecha = jdbc.queryForObject(
                "SELECT fecha_borrado_datos FROM competicion WHERE id = ?", java.sql.Timestamp.class, id);
        return fecha == null ? null : fecha.toInstant();
    }

    private List<String> nombres() {
        return jdbc.queryForList("SELECT p.nombre FROM participante p JOIN equipo e ON e.id = p.equipo_id "
                + "WHERE e.competicion_id = ? ORDER BY p.id", String.class, id);
    }

    private boolean oculta() {
        return jdbc.queryForObject("SELECT clasificacion_oculta FROM competicion WHERE id = ?", Boolean.class, id);
    }

    // --- el borrado y "Eliminar" ---

    @Test
    void eliminarPrimeroYBorrarDespuesNoDaErrorNiBorraNada() throws Exception {
        Resultado<Integer> b = coordinador.coordinar(id,
                () -> competicionService.eliminar(org.getId(), id),
                borrado::ejecutarPendientes);

        assertThat(b.error()).isNull();
        assertThat(b.valor()).isZero();
        assertThat(contar("competicion", "id", id)).isZero();
        assertThat(contar("equipo", "competicion_id", id)).isZero();
    }

    @Test
    void borrarPrimeroYEliminarDespuesElimina() throws Exception {
        Resultado<ResultActions> b = coordinador.coordinar(id,
                () -> borradoCompeticion.borrar(id),
                () -> api.eliminar(id));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertThat(contar("competicion", "id", id)).isZero();
        assertThat(contar("equipo", "competicion_id", id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from participante p where not exists "
                + "(select 1 from equipo e where e.id = p.equipo_id)", Integer.class)).isZero();
    }

    // --- el borrado y "Publicar clasificación" ---

    @Test
    void publicarPrimeroYBorrarDespuesSeAplicanLosDos() throws Exception {
        jdbc.update("UPDATE competicion SET clasificacion_oculta = true WHERE id = ?", id);

        Resultado<Integer> b = coordinador.coordinar(id,
                () -> visibilidad.publicar(org.getId(), id),
                borrado::ejecutarPendientes);

        assertThat(b.error()).isNull();
        assertThat(b.valor()).isEqualTo(1);
        assertThat(oculta()).isFalse();
        assertThat(fechaBorrado()).isEqualTo(CIERRE);
        assertThat(nombres()).containsExactly("Integrante 1", "Integrante 2");
    }

    @Test
    void borrarPrimeroYPublicarDespuesSeAplicanLosDos() throws Exception {
        jdbc.update("UPDATE competicion SET clasificacion_oculta = true WHERE id = ?", id);

        Resultado<ResultActions> b = coordinador.coordinar(id,
                () -> borradoCompeticion.borrar(id),
                () -> api.publicar(id));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isOk());
        assertThat(oculta()).isFalse();
        assertThat(fechaBorrado()).isEqualTo(CIERRE);
        assertThat(nombres()).containsExactly("Integrante 1", "Integrante 2");
    }

    // --- dos ejecuciones a la vez ---

    @Test
    void dosEjecucionesALaVezUnaBorraYLaOtraNoHaceNada() throws Exception {
        int[] deA = new int[1];

        Resultado<Integer> b = coordinador.coordinar(id,
                () -> {
                    deA[0] = borrado.ejecutarPendientes();
                    reloj.avanzar(Duration.ofHours(1));   // si B volviera a escribir, la fecha cambiaría
                },
                borrado::ejecutarPendientes);

        assertThat(b.error()).isNull();
        assertThat(deA[0]).isEqualTo(1);
        assertThat(b.valor()).isZero();
        assertThat(fechaBorrado()).isEqualTo(CIERRE);
        assertThat(nombres()).containsExactly("Integrante 1", "Integrante 2");
    }
}
