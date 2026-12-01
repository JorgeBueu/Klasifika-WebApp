package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.CategoriaRequest;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.dto.CrearCompeticionRequest;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.PuntuacionRepository;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * RF34 con dos hilos reales contra PostgreSQL. La mecánica de sincronización (latches y
 * pg_stat_activity, sin sleep) está en {@link CoordinadorBloqueo}: aquí A es "Empezar" o un
 * cambio de configuración, y B la operación que llega a la vez.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ConcurrenciaIT {

    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionService competicionService;
    @Autowired private ConfiguracionService configuracion;
    @Autowired private CategoriaService categoriaService;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private PuntuacionRepository puntuaciones;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;

    private ExecutorService hilos;
    private CoordinadorBloqueo coordinador;
    private Organizacion org;
    private long id;

    @BeforeEach
    void preparar() {
        hilos = Executors.newFixedThreadPool(2);
        coordinador = new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
        org = datos.crearOrganizacion("bonobo");
        id = competicionService.crear(org.getId(),
                new CrearCompeticionRequest("San Granito 2027", DatosPrueba.fechaFutura())).id();
        // 16 bloques, 10 vías y los puntos del San Granito (la versión pasa de 0 a 1)
        configuracion.guardar(org.getId(), id, ModoGuardado.BORRADOR,
                datosCompletos("San Granito 2027", 2, 16, 10, 10, 0));
    }

    /** Petición de guardado con todos los datos; solo varía lo que interesa a cada test. */
    private static ConfiguracionRequest datosCompletos(String nombre, int personas, int bloques, int vias,
                                                       int puntosBloque1, long version) {
        return new ConfiguracionRequest(nombre, DatosPrueba.fechaFutura().toString(), personas, bloques,
                vias, 3, 3, Map.of("BLOQUE_INTENTO_1", puntosBloque1, "BLOQUE_INTENTO_2", 8,
                        "BLOQUE_INTENTO_3", 5, "VIA_ZONA_1", 5, "VIA_ZONA_2", 10,
                        "VIA_ZONA_3", 20, "VIA_SIN_ZONA", 0), version);
    }

    /** Versión que lee el organizador antes de que otro empiece (después del guardado de preparar). */
    private long versionLeida() {
        return jdbc.queryForObject("select version from competicion where id = ?", Long.class, id);
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- Casos: "Empezar" (hilo A) llega antes que un cambio de configuración (hilo B) ---

    @Test
    void cambioDePuntosMientrasEmpiezaSeRechazaYLosPuntosNoCambian() throws Exception {
        long version = versionLeida();
        Throwable errorDeB = bloqueandoComoEmpezar(
                () -> configuracion.guardar(org.getId(), id, ModoGuardado.EDICION,
                        datosCompletos("San Granito 2027", 2, 16, 10, 99, version)));

        assertThat(errorDeB).isInstanceOf(NegocioException.class);
        assertThat(((NegocioException) errorDeB).getCodigos()).containsExactly("CONFIGURACION_BLOQUEADA");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10);
        assertThat(estado()).isEqualTo("EN_CURSO");
    }

    @Test
    void cambioDeNumeroDePruebasMientrasEmpiezaSeRechazaYNoSeTocanLasPruebas() throws Exception {
        long version = versionLeida();
        Throwable errorDeB = bloqueandoComoEmpezar(
                () -> configuracion.guardar(org.getId(), id, ModoGuardado.EDICION,
                        datosCompletos("San Granito 2027", 2, 3, 3, 10, version)));

        assertThat(((NegocioException) errorDeB).getCodigos()).containsExactly("CONFIGURACION_BLOQUEADA");
        assertThat(contar("prueba", "BLOQUE")).isEqualTo(16);
        assertThat(contar("prueba", "VIA")).isEqualTo(10);
    }

    @Test
    void nuevaCategoriaMientrasEmpiezaSeRechazaYNoSeCrea() throws Exception {
        Throwable errorDeB = bloqueandoComoEmpezar(
                () -> categoriaService.crear(org.getId(), id, new CategoriaRequest("Femenina")));

        assertThat(((NegocioException) errorDeB).getCodigos()).containsExactly("CONFIGURACION_BLOQUEADA");
        assertThat(jdbc.queryForObject("select count(*) from categoria where competicion_id = ?",
                Integer.class, id)).isZero();
    }

    @Test
    void cambioDeDatosMientrasEmpiezaSeRechazaYElNombreNoCambia() throws Exception {
        long version = versionLeida();
        Throwable errorDeB = bloqueandoComoEmpezar(
                () -> configuracion.guardar(org.getId(), id, ModoGuardado.EDICION,
                        datosCompletos("Otro nombre", 1, 16, 10, 10, version)));

        assertThat(((NegocioException) errorDeB).getCodigos()).containsExactly("CONFIGURACION_BLOQUEADA");
        assertThat(jdbc.queryForObject("select nombre from competicion where id = ?", String.class, id))
                .isEqualTo("San Granito 2027");
    }

    // --- Caso inverso: el cambio de configuración (hilo A) llega antes que "Empezar" (hilo B) ---

    @Test
    void empezarEsperaAUnCambioDePuntosEnCursoYLoVeConfirmado() throws Exception {
        // Competición lista para empezar salvo por los puntos: todo a 0, así que "Empezar" fallaría
        // con PUNTOS_A_CERO_* si leyera los puntos antes de que A los confirme.
        configuracion.guardar(org.getId(), id, ModoGuardado.BORRADOR, new ConfiguracionRequest(
                "San Granito 2027", DatosPrueba.fechaFutura().toString(), 2, 16, 10, 3, 3, Map.of(
                "BLOQUE_INTENTO_1", 0, "BLOQUE_INTENTO_2", 0, "BLOQUE_INTENTO_3", 0,
                "VIA_ZONA_1", 0, "VIA_ZONA_2", 0, "VIA_ZONA_3", 0, "VIA_SIN_ZONA", 0), versionLeida()));
        categoriaService.crear(org.getId(), id, new CategoriaRequest("Mixta"));
        // abrir la inscripción ya no se hace con el cambio de estado simple (RF21): se prepara
        // por repositorio, solo para tener el estado de partida
        datos.ponerEstado(competiciones.findById(id).orElseThrow(), EstadoCompeticion.INSCRIPCION_ABIERTA);

        // A: es "el organizador que está guardando puntos"; los deja en 10 y 5 al confirmar
        Throwable errorDeB = coordinar(
                () -> {
                    puntuaciones.findByCompeticionIdAndTipoPrueba(id, TipoPrueba.BLOQUE).stream()
                            .filter(p -> p.getEtiqueta().equals("BLOQUE_INTENTO_1"))
                            .forEach(p -> p.setPuntos(10));
                    puntuaciones.findByCompeticionIdAndTipoPrueba(id, TipoPrueba.VIA).stream()
                            .filter(p -> p.getEtiqueta().equals("VIA_SIN_ZONA"))
                            .forEach(p -> p.setPuntos(5));
                },
                () -> competicionService.cambiarEstado(org.getId(), id, new CambiarEstadoRequest("EN_CURSO", null)));

        // B esperó, vio los puntos ya confirmados y pudo empezar: nunca queda un cambio "después"
        assertThat(errorDeB).isNull();
        assertThat(estado()).isEqualTo("EN_CURSO");
        assertThat(puntos("BLOQUE_INTENTO_1")).isEqualTo(10);
        assertThat(puntos("VIA_SIN_ZONA")).isEqualTo(5);
    }

    // --- Mecánica común ---

    /** A = "Empezar" (pone EN_CURSO tras soltar); B = la operación de configuración dada. */
    private Throwable bloqueandoComoEmpezar(Runnable operacionB) throws Exception {
        return coordinar(
                () -> competiciones.findParaModificar(id, org.getId()).orElseThrow()
                        .setEstado(EstadoCompeticion.EN_CURSO),
                operacionB);
    }

    /**
     * Delegado en {@link CoordinadorBloqueo}. Devuelve la excepción con la que acabó B, o null si
     * B terminó bien.
     */
    private Throwable coordinar(Runnable cambioDeA, Runnable operacionB) throws Exception {
        return coordinador.coordinar(id, cambioDeA, () -> {
            operacionB.run();
            return null;
        }).error();
    }

    private String estado() {
        return jdbc.queryForObject("select estado from competicion where id = ?", String.class, id);
    }

    private int puntos(String etiqueta) {
        return jdbc.queryForObject("select puntos from puntuacion where competicion_id = ? and etiqueta = ?",
                Integer.class, id, etiqueta);
    }

    private int contar(String tabla, String tipo) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where competicion_id = ? and tipo = ?",
                Integer.class, id, tipo);
    }
}
