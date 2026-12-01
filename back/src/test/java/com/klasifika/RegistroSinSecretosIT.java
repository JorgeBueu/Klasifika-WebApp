package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.dto.PinNovoRequest;
import com.klasifika.dto.PinTemporalDto;
import com.klasifika.dto.UnirseRequest;
import com.klasifika.dto.XaEstouRequest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF27 y RF12: ningún PIN ni token de sesión queda en los registros ni en la base de datos en
 * claro. Se activa el registro DEBUG de Spring Web y Spring Security (el más detallado que
 * usaría alguien al depurar) y se recorre todo el flujo: alta del equipo, "Unirme ao equipo",
 * "Restablecer PIN", elección del PIN nuevo y "Xa estou no equipo".
 */
@SpringBootTest(properties = {
        "logging.level.org.springframework.web=DEBUG",
        "logging.level.org.springframework.security=DEBUG"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class RegistroSinSecretosIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PIN_LUCIA = "4827";
    private static final String PIN_NUEVO = "3718";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    @Test
    void ningunPinNiTokenApareceEnLosRegistrosYEnLaBaseDeDatosSoloHayResumenes(CapturedOutput salida)
            throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        ClienteApi api = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        Competicion comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        Categoria mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);

        // alta del equipo por la API (el código sí puede aparecer en los registros)
        JsonNode equipo = leer(api.crearEquipo(comp.getId(), "Rocainómanas", mixta.getId())
                .andExpect(status().isCreated()));
        long equipoId = equipo.get("id").asLong();
        String codigo = equipo.get("codigo").asText();

        ClienteParticipante cliente = new ClienteParticipante(mvc);
        JsonNode lucia = leer(cliente.unirse(codigo, "Lucía", "M", PIN_LUCIA).andExpect(status().isCreated()));
        String tokenUnirse = lucia.get("tokenSesion").asText();
        long idLucia = lucia.get("participante").get("participanteId").asLong();
        cliente.yo(tokenUnirse).andExpect(status().isOk());

        String temporal = leer(api.restablecerPin(comp.getId(), equipoId, idLucia)
                .andExpect(status().isOk())).get("pinTemporal").asText();
        // el PIN temporal en una respuesta de error de entrada: tampoco debe registrarse
        cliente.xaEstou(codigo, idLucia, "0852").andExpect(status().isUnauthorized());
        cliente.xaEstou(codigo, idLucia, temporal).andExpect(status().isOk());
        String tokenNuevo = leer(cliente.pinNovo(codigo, idLucia, temporal, PIN_NUEVO)
                .andExpect(status().isOk())).get("tokenSesion").asText();
        String tokenReentrada = leer(new ClienteParticipante(mvc).xaEstou(codigo, idLucia, PIN_NUEVO)
                .andExpect(status().isOk())).get("tokenSesion").asText();

        String registro = salida.getAll();
        for (String secreto : List.of(tokenUnirse, tokenNuevo, tokenReentrada)) {
            assertThat(registro).as("token de sesión en el registro").doesNotContain(secreto);
        }
        assertThat(registro).as("PIN con su clave JSON").doesNotContain(
                "\"pin\":", "\"pinActual\":", "\"pinNovo\":", "\"pinTemporal\":",
                "\"" + PIN_LUCIA + "\"", "\"" + PIN_NUEVO + "\"", "\"" + temporal + "\"");

        // en la base de datos solo hay resúmenes: BCrypt para el PIN y SHA-256 para la sesión
        Map<String, Object> fila = jdbc.queryForMap(
                "select hash_pin, hash_token_sesion from participante where id = ?", idLucia);
        assertThat((String) fila.get("hash_pin")).startsWith("$2a$");
        assertThat((String) fila.get("hash_token_sesion")).matches("^[0-9a-f]{64}$")
                .isNotIn(tokenUnirse, tokenNuevo, tokenReentrada);
        Integer columnasConSecretos = jdbc.queryForObject(
                "select count(*) from participante where hash_pin in (?, ?, ?) or hash_token_sesion in (?, ?, ?)",
                Integer.class, PIN_LUCIA, PIN_NUEVO, temporal, tokenUnirse, tokenNuevo, tokenReentrada);
        assertThat(columnasConSecretos).isZero();
    }

    @Test
    void lasPeticionesQueLlevanPinEnmascaranElPinEnToString() {
        assertThat(new UnirseRequest("K7M4XQ", "Lucía", "M", "4827").toString())
                .doesNotContain("4827").contains("****");
        assertThat(new XaEstouRequest("K7M4XQ", 7L, "4827").toString())
                .doesNotContain("4827").contains("****");
        assertThat(new PinNovoRequest("K7M4XQ", 7L, "4827", "3718").toString())
                .doesNotContain("4827", "3718").contains("****");
        assertThat(new PinTemporalDto("4827").toString()).doesNotContain("4827").contains("****");
    }
}
