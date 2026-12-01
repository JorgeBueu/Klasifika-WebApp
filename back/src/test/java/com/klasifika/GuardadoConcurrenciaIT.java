package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.CategoriaRequest;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.dto.CrearCompeticionRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.service.CategoriaService;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.ConfiguracionService;
import com.klasifika.service.ModoGuardado;
import java.util.Map;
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
 * RF11, RF12 y RF20 con dos hilos reales contra PostgreSQL (mecánica en {@link CoordinadorBloqueo}):
 * A tiene bloqueada la fila de la competición y hace su cambio; B llega mientras tanto, espera y
 * ve lo que A dejó confirmado. El resultado tiene que ser el de dos operaciones una detrás de otra.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class GuardadoConcurrenciaIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private ConfiguracionService configuracion;
    @Autowired private CompeticionService competicionService;
    @Autowired private CategoriaService categoriaService;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;

    private ExecutorService hilos;
    private CoordinadorBloqueo coordinador;
    private Organizacion org;
    private long id;
    private String fecha;

    @BeforeEach
    void preparar() {
        hilos = Executors.newFixedThreadPool(2);
        coordinador = new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
        org = datos.crearOrganizacion("bonobo");
        fecha = DatosPrueba.fechaFutura().toString();
        id = competicionService.crear(org.getId(),
                new CrearCompeticionRequest("Proba Bonobo", DatosPrueba.fechaFutura())).id();
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- utilidades ---

    private ConfiguracionRequest datosConPuntos(String nombre, int puntosBloque1, long version) {
        return new ConfiguracionRequest(nombre, fecha, 2, 6, 4, 3, 3, Map.of(
                "BLOQUE_INTENTO_1", puntosBloque1, "BLOQUE_INTENTO_2", 8, "BLOQUE_INTENTO_3", 5,
                "VIA_ZONA_1", 5, "VIA_ZONA_2", 10, "VIA_ZONA_3", 20, "VIA_SIN_ZONA", 0), version);
    }

    private Runnable guardar(ModoGuardado modo, int puntosBloque1, long version) {
        return () -> configuracion.guardar(org.getId(), id, modo,
                datosConPuntos("Proba Bonobo", puntosBloque1, version));
    }

    private java.util.concurrent.Callable<Object> guardarB(ModoGuardado modo, int puntosBloque1, long version) {
        return () -> {
            guardar(modo, puntosBloque1, version).run();
            return null;
        };
    }

    private static String codigoDe(Throwable error) {
        assertThat(error).isInstanceOf(NegocioException.class);
        assertThat(((NegocioException) error).getCodigos()).hasSize(1);
        return ((NegocioException) error).getCodigos().get(0);
    }

    private String estado() {
        return jdbc.queryForObject("select estado from competicion where id = ?", String.class, id);
    }

    private int puntos(String etiqueta) {
        return jdbc.queryForObject("select puntos from puntuacion where competicion_id = ? and etiqueta = ?",
                Integer.class, id, etiqueta);
    }

    private int version() {
        return jdbc.queryForObject("select version from competicion where id = ?", Integer.class, id);
    }

    // --- Borrador y abrir inscripción a la vez, desde la misma versión ---

    @Test
    void borradorPrimeroYAbrirDespuesDaCompeticionModificadaYSigueEnBorrador() throws Exception {
        var b = coordinador.coordinar(id, guardar(ModoGuardado.BORRADOR, 10, 0),
                guardarB(ModoGuardado.ABRIR_INSCRIPCION, 12, 0));

        assertThat(codigoDe(b.error())).isEqualTo("COMPETICION_MODIFICADA");
        assertThat(estado()).isEqualTo("BORRADOR");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10); // los datos del primero
        assertThat(version()).isEqualTo(1);
    }

    @Test
    void abrirPrimeroYBorradorDespuesDaCompeticionNoEnBorrador() throws Exception {
        categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta"));
        var b = coordinador.coordinar(id, guardar(ModoGuardado.ABRIR_INSCRIPCION, 10, 0),
                guardarB(ModoGuardado.BORRADOR, 12, 0));

        assertThat(codigoDe(b.error())).isEqualTo("COMPETICION_NO_EN_BORRADOR");
        assertThat(estado()).isEqualTo("INSCRIPCION_ABIERTA");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10);
    }

    @Test
    void dosAbrirInscripcionUnoAbreConSusDatosYElOtroTransicionNoPermitida() throws Exception {
        categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta"));
        var b = coordinador.coordinar(id, guardar(ModoGuardado.ABRIR_INSCRIPCION, 10, 0),
                guardarB(ModoGuardado.ABRIR_INSCRIPCION, 12, 0));

        assertThat(codigoDe(b.error())).isEqualTo("TRANSICION_NO_PERMITIDA");
        assertThat(estado()).isEqualTo("INSCRIPCION_ABIERTA");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10); // sin los datos del segundo
        assertThat(version()).isEqualTo(1);
    }

    @Test
    void dosConfiguracionDesdeLaMismaVersionElSegundoRecibeCompeticionModificada() throws Exception {
        var b = coordinador.coordinar(id, guardar(ModoGuardado.EDICION, 10, 0),
                guardarB(ModoGuardado.EDICION, 12, 0));

        assertThat(codigoDe(b.error())).isEqualTo("COMPETICION_MODIFICADA");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10);
        assertThat(version()).isEqualTo(1);
    }

    @Test
    void empezarPrimeroYConfiguracionDespuesDaConfiguracionBloqueadaNoCompeticionModificada()
            throws Exception {
        // Preparación: inscripción abierta con una categoría y puntos, para poder empezar
        categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta"));
        configuracion.guardar(org.getId(), id, ModoGuardado.ABRIR_INSCRIPCION,
                datosConPuntos("Proba Bonobo", 10, 0));

        var b = coordinador.coordinar(id,
                () -> competicionService.cambiarEstado(org.getId(), id, new CambiarEstadoRequest("EN_CURSO", null)),
                guardarB(ModoGuardado.EDICION, 12, 1));

        // "Empezar" subió la versión a 2, pero el bloqueo de la configuración va antes
        assertThat(codigoDe(b.error())).isEqualTo("CONFIGURACION_BLOQUEADA");
        assertThat(estado()).isEqualTo("EN_CURSO");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10);
    }

    // --- Abrir inscripción y eliminar la única categoría, en los dos órdenes (RF1 y RF4) ---

    @Test
    void abrirPrimeroYEliminarLaUnicaCategoriaDespuesDaUltimaCategoria() throws Exception {
        long categoria = categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta")).id();

        var b = coordinador.coordinar(id, guardar(ModoGuardado.ABRIR_INSCRIPCION, 10, 0), () -> {
            categoriaService.eliminar(org.getId(), id, categoria);
            return null;
        });

        assertThat(codigoDe(b.error())).isEqualTo("ULTIMA_CATEGORIA");
        assertThat(estado()).isEqualTo("INSCRIPCION_ABIERTA");
        assertThat(contarCategorias()).isEqualTo(1);
    }

    @Test
    void eliminarLaUnicaCategoriaPrimeroYAbrirDespuesDaSinCategoriasYSigueEnBorrador() throws Exception {
        long categoria = categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta")).id();

        var b = coordinador.coordinar(id, () -> categoriaService.eliminar(org.getId(), id, categoria),
                guardarB(ModoGuardado.ABRIR_INSCRIPCION, 10, 0));

        assertThat(codigoDe(b.error())).isEqualTo("SIN_CATEGORIAS");
        assertThat(estado()).isEqualTo("BORRADOR");
        assertThat(contarCategorias()).isZero();
        assertThat(version()).isZero();
    }

    /** RF4: dos eliminaciones a la vez de las dos únicas categorías; una se hace y la otra no. */
    @Test
    void dosEliminacionesSimultaneasDeLasDosUnicasCategoriasUnaSeHaceYLaOtraDaUltimaCategoria()
            throws Exception {
        long mixta = categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta")).id();
        long feminina = categoriaService.crear(org.getId(), id, new CategoriaRequest("Feminina")).id();
        guardar(ModoGuardado.ABRIR_INSCRIPCION, 10, 0).run();

        var b = coordinador.coordinar(id, () -> categoriaService.eliminar(org.getId(), id, mixta), () -> {
            categoriaService.eliminar(org.getId(), id, feminina);
            return null;
        });

        assertThat(codigoDe(b.error())).isEqualTo("ULTIMA_CATEGORIA");
        assertThat(contarCategorias()).isEqualTo(1);
    }

    private int contarCategorias() {
        return jdbc.queryForObject("select count(*) from categoria where competicion_id = ?",
                Integer.class, id);
    }

    // --- Carrera del nombre: dos borradores renombrados a la vez (D4) ---

    @Test
    void dosBorradoresRenombradosAlMismoTiempoUnoSeGuardaYElOtroRecibeSoloCompeticionDuplicada()
            throws Exception {
        // Dos borradores distintos de la misma organización; "id" (Proba Bonobo) es el primero
        String segundoNombre = "Copa";
        long segundo = competicionService.crear(org.getId(),
                new CrearCompeticionRequest(segundoNombre, DatosPrueba.fechaFutura())).id();
        ClienteApi api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        String nuevoNombre = "Nuevo nombre";

        // A (la competición "Copa") se renombra a "Nuevo nombre" sin confirmar todavía; B renombra
        // "Proba Bonobo" al mismo nombre: pasa la comprobación previa y espera en el índice único
        var b = coordinador.<ResultActions>coordinarTrasCambio(segundo, () -> {
            Competicion c = competiciones.findParaModificarPorId(segundo).orElseThrow();
            c.setNombre(nuevoNombre);
            competiciones.saveAndFlush(c);
        }, () -> api.gardarBorrador(id, ClienteApi.config(nuevoNombre, fecha, 2, 16, 10,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, 0L)));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_DUPLICADA\"]}"))
                .andExpect(jsonPath("$.codigos.length()").value(1))
                .andExpect(jsonPath("$.campos.nombre").value("COMPETICION_DUPLICADA"));
        // no se guardó nada de B: ni el nombre ni las pruebas ni la versión
        assertThat(jdbc.queryForObject("select nombre from competicion where id = ?", String.class, id))
                .isEqualTo("Proba Bonobo");
        assertThat(jdbc.queryForObject("select count(*) from prueba where competicion_id = ?",
                Integer.class, id)).isZero();
        assertThat(version()).isZero();
        assertThat(jdbc.queryForObject("select nombre from competicion where id = ?", String.class, segundo))
                .isEqualTo(nuevoNombre);
    }
}
