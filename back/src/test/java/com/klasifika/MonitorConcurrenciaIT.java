package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.dto.ResultadosRequest.ResultadoItem;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.UsuarioRepository;
import com.klasifika.service.MonitorService;
import com.klasifika.service.ResultadosMonitorService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * RF7: eliminar un monitor y asignarle una vía a la vez. Las dos operaciones bloquean primero la
 * fila del monitor (D2), así que el resultado es el de hacerlas una detrás de otra. Dos casos
 * deterministas (A tiene la fila del monitor bloqueada, B espera y A confirma) y una carrera real
 * repetida, en la que cualquiera de los dos órdenes vale pero nunca un error interno.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class MonitorConcurrenciaIT {

    private static final long ESPERA_SEGUNDOS = 20;

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PruebaRepository pruebas;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private MonitorService monitorService;
    @Autowired private ResultadosMonitorService resultadosMonitorService;

    private ExecutorService hilos;
    private Organizacion org;
    private ClienteApi api;
    private long compId;

    @BeforeEach
    void preparar() throws Exception {
        hilos = Executors.newFixedThreadPool(2);
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        compId = api.crearCompeticion("San Granito " + UUID.randomUUID().toString().substring(0, 6));
        api.abrirInscripcionCon(compId, 2, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA);
        api.estado(compId, "EN_CURSO");
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    private Usuario monitor() {
        return datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
    }

    private Prueba via(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(numero - 1);
    }

    private Long monitorDe(Prueba p) {
        return jdbc.queryForObject("select monitor_id from prueba where id = ?", Long.class, p.getId());
    }

    private boolean existe(Usuario u) {
        return jdbc.queryForObject("select count(*) from usuario where id = ?", Integer.class, u.getId()) == 1;
    }

    private boolean hayUnaSesionEsperandoUnBloqueo() {
        Integer n = jdbc.queryForObject("select count(*) from pg_stat_activity "
                + "where datname = current_database() and wait_event_type = 'Lock'", Integer.class);
        return n != null && n > 0;
    }

    /**
     * A abre una transacción, bloquea la fila del monitor y espera; se lanza B; cuando B está
     * parada en ese bloqueo, A aplica su cambio y confirma. Devuelve lo que respondió B.
     */
    private MockHttpServletResponse conMonitorBloqueadoPorA(Usuario monitor, Runnable cambioDeA,
                                                            Callable<MockHttpServletResponse> operacionB)
            throws Exception {
        CountDownLatch bloqueado = new CountDownLatch(1);
        CountDownLatch soltar = new CountDownLatch(1);
        Future<?> a = hilos.submit(() -> new TransactionTemplate(txManager).executeWithoutResult(tx -> {
            usuarios.findParaModificar(monitor.getId(), org.getId()).orElseThrow();
            bloqueado.countDown();
            try {
                if (!soltar.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Tiempo agotado");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            cambioDeA.run();
        }));
        assertThat(bloqueado.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS)).isTrue();

        Future<MockHttpServletResponse> b = hilos.submit(operacionB);
        await().atMost(ESPERA_SEGUNDOS, TimeUnit.SECONDS).until(this::hayUnaSesionEsperandoUnBloqueo);
        assertThat(b.isDone()).as("B espera la fila del monitor").isFalse();

        soltar.countDown();
        a.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
        return b.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
    }

    @Test
    void siLaEliminacionVaAntesLaAsignacionRecibeMonitorNoEncontrado() throws Exception {
        Usuario uxia = monitor();
        Prueba v1 = via(1);

        MockHttpServletResponse b = conMonitorBloqueadoPorA(uxia,
                () -> {
                    pruebas.quitarMonitor(uxia.getId());
                    usuarios.deleteById(uxia.getId());
                },
                () -> api.asignarVia(compId, v1.getId(), uxia.getId()).andReturn().getResponse());

        assertThat(b.getStatus()).isEqualTo(404);
        assertThat(b.getContentAsString()).isEqualTo("{\"codigos\":[\"MONITOR_NO_ENCONTRADO\"]}");
        assertThat(existe(uxia)).isFalse();
        assertThat(monitorDe(v1)).isNull();
    }

    @Test
    void siLaAsignacionVaAntesLaEliminacionDejaLaViaSinMonitor() throws Exception {
        Usuario uxia = monitor();
        Prueba v1 = via(1);

        MockHttpServletResponse b = conMonitorBloqueadoPorA(uxia,
                () -> jdbc.update("update prueba set monitor_id = ? where id = ?", uxia.getId(), v1.getId()),
                () -> api.eliminarMonitor(uxia.getId()).andReturn().getResponse());

        assertThat(b.getStatus()).isEqualTo(204);
        assertThat(existe(uxia)).isFalse();
        assertThat(monitorDe(v1)).as("la vía asignada justo antes queda sin monitor").isNull();
    }

    private long participanteEnLaCompeticion() {
        var comp = competiciones.findById(compId).orElseThrow();
        var categoria = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        var equipo = datos.crearEquipoDirecto(comp, categoria, "Rocainómanas", datos.codigoUnico());
        return datos.crearParticipanteDirecto(equipo, "Marta", "8901").getId();
    }

    private ResultadosRequest marcaZona2(long participanteId) {
        return new ResultadosRequest(List.of(new ResultadoItem(participanteId, "VIA_ZONA_2")));
    }

    /** RF7: si la eliminación va antes, el registro de ese monitor ya no tiene vía (VIA_NO_ASIGNADA, no 500). */
    @Test
    void siLaEliminacionVaAntesElRegistroDelMonitorRecibeViaNoAsignada() throws Exception {
        Usuario uxia = monitor();
        Prueba v1 = via(1);
        datos.asignarVia(v1, uxia);
        long marta = participanteEnLaCompeticion();
        ClienteApi apiUxia = new ClienteApi(mvc, datos.token(uxia));

        MockHttpServletResponse b = conMonitorBloqueadoPorA(uxia,
                () -> monitorService.eliminar(org.getId(), uxia.getId()),
                () -> apiUxia.monitorRegistrar(compId, v1.getId(), ClienteApi.items(marta, "VIA_ZONA_2"))
                        .andReturn().getResponse());

        assertThat(b.getStatus()).isEqualTo(403);
        assertThat(b.getContentAsString()).isEqualTo("{\"codigos\":[\"VIA_NO_ASIGNADA\"]}");
        assertThat(existe(uxia)).isFalse();
        assertThat(resultados()).isZero();
    }

    /** RF7: si el registro va antes, la eliminación se rechaza con MONITOR_CON_RESULTADOS y el monitor sigue. */
    @Test
    void siElRegistroVaAntesLaEliminacionRecibeMonitorConResultados() throws Exception {
        Usuario uxia = monitor();
        Prueba v1 = via(1);
        datos.asignarVia(v1, uxia);
        long marta = participanteEnLaCompeticion();

        MockHttpServletResponse b = conMonitorBloqueadoPorA(uxia,
                () -> resultadosMonitorService.registrar(org.getId(), uxia.getId(), compId, v1.getId(), marcaZona2(marta)),
                () -> api.eliminarMonitor(uxia.getId()).andReturn().getResponse());

        assertThat(b.getStatus()).isEqualTo(409);
        assertThat(b.getContentAsString()).isEqualTo("{\"codigos\":[\"MONITOR_CON_RESULTADOS\"]}");
        assertThat(existe(uxia)).isTrue();
        assertThat(resultados()).isEqualTo(1);
    }

    @Test
    void carreraRealDeEliminarYRegistrarNuncaDaErrorInterno() throws Exception {
        long marta = participanteEnLaCompeticion();
        for (int i = 0; i < 10; i++) {
            // sin resultado previo: registrar una marca igual a la guardada no escribiría nada ni cambiaría de autor
            jdbc.update("delete from resultado");
            Usuario uxia = monitor();
            Prueba v1 = via(1);
            datos.asignarVia(v1, uxia);
            ClienteApi apiUxia = new ClienteApi(mvc, datos.token(uxia));
            CountDownLatch salida = new CountDownLatch(1);

            Future<MockHttpServletResponse> eliminar = hilos.submit(() -> {
                salida.await();
                return api.eliminarMonitor(uxia.getId()).andReturn().getResponse();
            });
            Future<MockHttpServletResponse> registrar = hilos.submit(() -> {
                salida.await();
                return apiUxia.monitorRegistrar(compId, v1.getId(), ClienteApi.items(marta, "VIA_ZONA_2"))
                        .andReturn().getResponse();
            });
            salida.countDown();
            MockHttpServletResponse respEliminar = eliminar.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            MockHttpServletResponse respRegistrar = registrar.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);

            // Solo valen dos órdenes: registro y luego eliminación rechazada, o eliminación y luego registro rechazado.
            if (respRegistrar.getStatus() == 204 || respRegistrar.getStatus() == 200) {
                assertThat(respEliminar.getStatus()).as("eliminar, vuelta %d", i).isEqualTo(409);
                assertThat(respEliminar.getContentAsString()).contains("MONITOR_CON_RESULTADOS");
                assertThat(existe(uxia)).isTrue();
            } else {
                assertThat(respRegistrar.getStatus()).as("registrar, vuelta %d", i).isEqualTo(403);
                assertThat(respRegistrar.getContentAsString()).contains("VIA_NO_ASIGNADA");
                assertThat(respEliminar.getStatus()).as("eliminar, vuelta %d", i).isEqualTo(204);
                assertThat(existe(uxia)).isFalse();
            }
        }
    }

    private int resultados() {
        return jdbc.queryForObject("select count(*) from resultado", Integer.class);
    }

    @Test
    void carreraRealDeEliminarYAsignarNuncaDaErrorInterno() throws Exception {
        for (int i = 0; i < 10; i++) {
            Usuario uxia = monitor();
            Prueba v1 = via(1);
            CountDownLatch salida = new CountDownLatch(1);

            Future<MockHttpServletResponse> eliminar = hilos.submit(() -> {
                salida.await();
                return api.eliminarMonitor(uxia.getId()).andReturn().getResponse();
            });
            Future<MockHttpServletResponse> asignar = hilos.submit(() -> {
                salida.await();
                return api.asignarVia(compId, v1.getId(), uxia.getId()).andReturn().getResponse();
            });
            salida.countDown();
            MockHttpServletResponse respEliminar = eliminar.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            MockHttpServletResponse respAsignar = asignar.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);

            assertThat(respEliminar.getStatus()).as("eliminar, vuelta %d", i).isEqualTo(204);
            List<Integer> validos = new ArrayList<>(List.of(200, 404));
            assertThat(respAsignar.getStatus()).as("asignar, vuelta %d", i).isIn(validos);
            if (respAsignar.getStatus() == 404) {
                assertThat(respAsignar.getContentAsString()).contains("MONITOR_NO_ENCONTRADO");
            }
            assertThat(existe(uxia)).isFalse();
            assertThat(monitorDe(v1)).as("la vía queda sin monitor en cualquier orden").isNull();
        }
    }
}
