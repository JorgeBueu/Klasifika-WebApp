package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.directo.CanalPublico;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Spec 011, T2 (RF31, D55, D67 en el servidor): el máximo de conexiones del canal público. Con la
 * propiedad {@code klasifika.directo.publico.maximo=2} la tercera apertura recibe 503 DIRECTO_COMPLETO,
 * las dos abiertas siguen y la lectura normal sigue dando 200. Va en una clase aparte porque cambia
 * la configuración del contexto (y con ella el máximo que ven los demás IT, que usan 500).
 */
@SpringBootTest(properties = "klasifika.directo.publico.maximo=2")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class DirectoPublicoCompletoIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CanalPublico canal;
    @Autowired private CompeticionRepository competiciones;

    @Test
    void laTerceraAperturaDa503ConLasDosAbiertasIntactasYLaLecturaSigueEnPie() throws Exception {
        var org = datos.crearOrganizacion("bonobo");
        var organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        ClienteApi api = new ClienteApi(mvc, datos.token(organizador));
        long compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
        Competicion comp = competiciones.findById(compId).orElseThrow();
        String codigo = comp.getCodigoPublico();
        ClientePublico publico = new ClientePublico(mvc);

        MvcResult primera = publico.directo(codigo).andExpect(request().asyncStarted()).andReturn();
        MvcResult segunda = publico.directo(codigo).andExpect(request().asyncStarted()).andReturn();
        esperar(() -> texto(primera).contains("event:listo") && texto(segunda).contains("event:listo"));

        publico.directo(codigo).andExpect(status().isServiceUnavailable())
                .andExpect(content().json("{\"codigos\":[\"DIRECTO_COMPLETO\"]}"))
                .andExpect(header().string("X-Robots-Tag", "noindex"));

        assertThat(canal.suscriptores(compId)).isEqualTo(2);
        publico.clasificacion(codigo).andExpect(status().isOk());
        // al finalizar se cierran las dos y vuelve a haber hueco
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());
        esperar(() -> canal.suscriptores(compId) == 0);
        MvcResult nueva = publico.directo(codigo).andExpect(request().asyncStarted()).andReturn();
        esperar(() -> texto(nueva).contains("event:listo"));
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    private static String texto(MvcResult r) {
        try {
            return r.getResponse().getContentAsString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void esperar(BooleanSupplier condicion) throws InterruptedException {
        long limite = System.currentTimeMillis() + 3000;
        while (!condicion.getAsBoolean() && System.currentTimeMillis() < limite) {
            Thread.sleep(20);
        }
    }
}
