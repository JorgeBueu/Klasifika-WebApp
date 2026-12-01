package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF39: límite de códigos fallidos por origen (30 en 10 minutos -> 15 minutos de bloqueo). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class LimiteCodigosIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;

    private Competicion comp;
    private Categoria mixta;
    private String codigo;

    @BeforeEach
    void preparar() {
        Organizacion org = datos.crearOrganizacion("bonobo");
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    /** Un código con formato correcto que no existe. */
    private String inventado() {
        return datos.codigoUnico();
    }

    private void fallos(ClienteParticipante cliente, int n) throws Exception {
        for (int i = 0; i < n; i++) {
            cliente.consultar(inventado()).andExpect(status().isNotFound())
                    .andExpect(content().json(error("CODIGO_NO_VALIDO")));
        }
    }

    private static Instant reintentarDesde(ResultActions r) throws Exception {
        JsonNode cuerpo = JSON.readTree(r.andReturn().getResponse().getContentAsString());
        return Instant.parse(cuerpo.get("reintentarDesde").asText());
    }

    @Test
    void elFalloTreintaTodaviaEsCodigoNoValidoYElTreintaYUnoYaEstaBloqueado() throws Exception {
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        Instant inicio = reloj.instant();

        fallos(cliente, 29);
        cliente.consultar(inventado()).andExpect(status().isNotFound())          // el 30.º
                .andExpect(content().json(error("CODIGO_NO_VALIDO")));

        // el 31.º, aunque el código sea válido, ya no se mira
        ResultActions bloqueado = cliente.consultar(codigo);
        bloqueado.andExpect(status().isTooManyRequests())
                .andExpect(content().json(error("DEMASIADOS_INTENTOS_CODIGO")))
                .andExpect(header().string("Retry-After", "900"));
        assertThat(reintentarDesde(bloqueado)).isEqualTo(inicio.plus(Duration.ofMinutes(15)));
    }

    @Test
    void duranteElBloqueoTodasLasOperacionesConCodigoDevuelvenLaMismaHora() throws Exception {
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        fallos(cliente, 30);
        Instant hora = reintentarDesde(cliente.consultar(codigo));

        reloj.avanzar(Duration.ofMinutes(1));
        cliente.consultar(inventado()).andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "840"));   // quedan 14 minutos
        ResultActions union = cliente.unirse(codigo, "Lucía", "M", "4827");
        union.andExpect(status().isTooManyRequests())
                .andExpect(content().json(error("DEMASIADOS_INTENTOS_CODIGO")));

        assertThat(reintentarDesde(union)).isEqualTo(hora);
        assertThat(reintentarDesde(cliente.consultar(inventado()))).isEqualTo(hora);
    }

    @Test
    void trasQuinceMinutosElCodigoValidoFuncionaYElOrigenEmpiezaDeCero() throws Exception {
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        fallos(cliente, 30);
        cliente.consultar(codigo).andExpect(status().isTooManyRequests());

        reloj.avanzar(Duration.ofMinutes(15));

        cliente.consultar(codigo).andExpect(status().isOk());
        fallos(cliente, 29);   // de cero: 29 fallos no bloquean
        cliente.consultar(codigo).andExpect(status().isOk());
    }

    @Test
    void losCodigosValidosYLasAltasNoCuentanComoFallos() throws Exception {
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        for (int i = 0; i < 200; i++) {
            cliente.consultar(codigo).andExpect(status().isOk());
        }
        for (int i = 0; i < 3; i++) {
            String otro = datos.codigoUnico();
            datos.crearEquipoDirecto(comp, mixta, "Equipo " + i, otro);
            cliente.unirse(otro, "Lucía", "M", "4827").andExpect(status().isCreated());
        }

        fallos(cliente, 29);   // si lo anterior hubiera contado, ya estaría bloqueado

        cliente.consultar(codigo).andExpect(status().isOk());
    }

    @Test
    void otroOrigenNoSeVeAfectado() throws Exception {
        ClienteParticipante bloqueado = new ClienteParticipante(mvc);
        ClienteParticipante otro = new ClienteParticipante(mvc);
        fallos(bloqueado, 30);
        bloqueado.consultar(codigo).andExpect(status().isTooManyRequests());

        otro.consultar(codigo).andExpect(status().isOk())
                .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"));
    }

    @Test
    void unaVentanaDeDiezMinutosVencidaNoAcumulaFallosAnteriores() throws Exception {
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        fallos(cliente, 29);
        reloj.avanzar(Duration.ofMinutes(11));
        fallos(cliente, 29);

        cliente.consultar(codigo).andExpect(status().isOk());
    }
}
