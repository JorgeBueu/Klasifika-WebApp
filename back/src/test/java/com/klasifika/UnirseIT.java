package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Rol;
import com.klasifika.repository.ParticipanteRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF10 a RF17, RF19, RF20 y RF34: consulta del código y "Unirme ao equipo". */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class UnirseIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Equipo equipo;
    private String codigo;
    private ClienteParticipante cliente;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        cliente = new ClienteParticipante(mvc);
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static String token(ResultActions r) throws Exception {
        JsonNode cuerpo = JSON.readTree(r.andReturn().getResponse().getContentAsString());
        return cuerpo.get("tokenSesion").asText();
    }

    private List<Participante> delEquipo(Equipo e) {
        return participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(e.getId());
    }

    // --- consulta (RF13, RF14) ---

    @Test
    void consultarConElCodigoEnMinusculasYConEspacioDevuelveElEquipoYSusPlazas() throws Exception {
        String escrito = codigo.substring(0, 3).toLowerCase() + " " + codigo.substring(3).toLowerCase();

        cliente.consultar(escrito).andExpect(status().isOk())
                .andExpect(jsonPath("$.competicionNombre").value(comp.getNombre()))
                .andExpect(jsonPath("$.organizacionNombre").value(org.getNombre()))
                .andExpect(jsonPath("$.equipoId").value(equipo.getId()))
                .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$.integrantes").isEmpty())
                .andExpect(jsonPath("$.plazasLibres").value(2));
    }

    @Test
    void laConsultaListaALosIntegrantesEnOrdenDeEntradaYNoDiceNadaDePinNiBloqueos() throws Exception {
        cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());

        String cuerpo = cliente.consultar(codigo).andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes.length()").value(1))
                .andExpect(jsonPath("$.integrantes[0].nombre").value("Lucía"))
                .andExpect(jsonPath("$.plazasLibres").value(1))
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("pin", "Pin", "hash", "talla", "bloque");
    }

    // --- unirse (RF14 a RF17, RF20) ---

    @Test
    void luciaSeUneConTallaMYPinYMartaSinTalla() throws Exception {
        ResultActions lucia = cliente.unirse(codigo, "Lucía", "M", "4827");
        lucia.andExpect(status().isCreated())
                .andExpect(jsonPath("$.debeElegirPin").value(false))
                .andExpect(jsonPath("$.tokenSesion").isString())
                .andExpect(jsonPath("$.participante.nombre").value("Lucía"))
                .andExpect(jsonPath("$.participante.tallaCamiseta").value("M"))
                .andExpect(jsonPath("$.participante.equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.participante.plazasLibres").value(1));
        String tokenLucia = token(lucia);
        assertThat(tokenLucia).matches("^[A-Za-z0-9_-]{43}$");

        Participante p = delEquipo(equipo).get(0);
        assertThat(p.getHashPin()).startsWith("$2a$").doesNotContain("4827");
        assertThat(p.isPinTemporal()).isFalse();
        assertThat(p.getIntentosPinFallidos()).isZero();
        assertThat(p.getBloqueosPinSeguidos()).isZero();
        assertThat(p.getFechaBloqueoPin()).isNull();
        assertThat(p.getHashTokenSesion()).matches("^[0-9a-f]{64}$").isNotEqualTo(tokenLucia);

        cliente.unirse(codigo, "Marta", null, "8901").andExpect(status().isCreated())
                .andExpect(jsonPath("$.participante.tallaCamiseta").doesNotExist())
                .andExpect(jsonPath("$.participante.plazasLibres").value(0));
        assertThat(delEquipo(equipo)).extracting(Participante::getTallaCamiseta)
                .containsExactly(com.klasifika.entity.TallaCamiseta.M, null);
    }

    @Test
    void unaTallaVaciaEquivaleASinTalla() throws Exception {
        cliente.unirse(codigo, "Marta", "", "8901").andExpect(status().isCreated())
                .andExpect(jsonPath("$.participante.tallaCamiseta").doesNotExist());
    }

    @Test
    void conElEquipoCompletoCualquierAltaEsEquipoCompleto() throws Exception {
        cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());
        cliente.unirse(codigo, "Marta", null, "8901").andExpect(status().isCreated());

        cliente.unirse(codigo, "Noa", null, "2580").andExpect(status().isConflict())
                .andExpect(content().json(error("EQUIPO_COMPLETO")));
        cliente.unirse(codigo, "Marta", null, "2580").andExpect(status().isConflict())
                .andExpect(content().json(error("EQUIPO_COMPLETO")));
        assertThat(delEquipo(equipo)).hasSize(2);
        cliente.consultar(codigo).andExpect(jsonPath("$.plazasLibres").value(0));
    }

    @Test
    void conPlazaLibreElMismoNombreSinMayusculasNiEspaciosEsDuplicado() throws Exception {
        cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());

        cliente.unirse(codigo, " lucía", null, "8901").andExpect(status().isConflict())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DUPLICADO")));
        assertThat(delEquipo(equipo)).hasSize(1);
    }

    @Test
    void elMismoNombreEnOtroEquipoNoEsDuplicado() throws Exception {
        String otroCodigo = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Croquis", otroCodigo);
        cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());

        cliente.unirse(otroCodigo, "Lucía", "M", "4827").andExpect(status().isCreated());
    }

    @Test
    void unaTallaFueraDeLaListaOEnMinusculaEsTallaInvalida() throws Exception {
        for (String talla : List.of("XXXL", "m", " M")) {
            cliente.unirse(codigo, "Lucía", talla, "4827").andExpect(status().isBadRequest())
                    .andExpect(content().json(error("TALLA_INVALIDA")));
        }
        assertThat(delEquipo(equipo)).isEmpty();
    }

    @Test
    void todasLasTallasDeLaListaSeAceptan() throws Exception {
        for (String talla : List.of("XS", "S", "M", "L", "XL", "XXL")) {
            Equipo e = datos.crearEquipoDirecto(comp, mixta, "Equipo " + talla, datos.codigoUnico());
            cliente.unirse(e.getCodigo(), "Lucía", talla, "4827").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.participante.tallaCamiseta").value(talla));
        }
    }

    @Test
    void elNombreNoPuedeEstarVacioNiPasarDe50Caracteres() throws Exception {
        cliente.unirse(codigo, "   ", null, "4827").andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        cliente.unirse(codigo, null, null, "4827").andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        cliente.unirse(codigo, "L".repeat(51), null, "4827").andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DEMASIADO_LARGO")));
        // 50 caracteres justos, y los espacios de los extremos se recortan
        cliente.unirse(codigo, "  " + "L".repeat(50) + "  ", null, "4827").andExpect(status().isCreated())
                .andExpect(jsonPath("$.participante.nombre").value("L".repeat(50)));
    }

    @Test
    void unPinQueNoSonCuatroCifrasEsPinInvalido() throws Exception {
        for (String pin : new String[] {"123", "12345", "12a4", "", null}) {
            cliente.unirse(codigo, "Lucía", null, pin).andExpect(status().isBadRequest())
                    .andExpect(content().json(error("PIN_INVALIDO")));
        }
        assertThat(delEquipo(equipo)).isEmpty();
    }

    @Test
    void losPinTrivialesSonPinDemasiadoFacil() throws Exception {
        for (String pin : List.of("0000", "7777", "3456", "6543", "6969")) {
            cliente.unirse(codigo, "Lucía", null, pin).andExpect(status().isBadRequest())
                    .andExpect(content().json(error("PIN_DEMASIADO_FACIL")));
        }
        assertThat(delEquipo(equipo)).isEmpty();
    }

    @Test
    void losPinNoTrivialesSeAceptan() throws Exception {
        for (String pin : List.of("8901", "1122", "2580", "1990")) {
            Equipo e = datos.crearEquipoDirecto(comp, mixta, "Equipo " + pin, datos.codigoUnico());
            cliente.unirse(e.getCodigo(), "Lucía", null, pin).andExpect(status().isCreated());
        }
    }

    @Test
    void unPinConCeroInicialSeConservaYSeAcepta() throws Exception {
        cliente.unirse(codigo, "Lucía", null, "0481").andExpect(status().isCreated());
    }

    // --- código no válido (RF13) ---

    @Test
    void todosLosCodigosQueNoDanAccesoDanExactamenteLaMismaRespuesta() throws Exception {
        Equipo borrado = datos.crearEquipoDirecto(comp, mixta, "Croquis", datos.codigoUnico());
        String codigoBorrado = borrado.getCodigo();
        api.eliminarEquipo(comp.getId(), borrado.getId()).andExpect(status().isNoContent());

        Equipo cambiado = datos.crearEquipoDirecto(comp, mixta, "Fisura Fina", datos.codigoUnico());
        String codigoViejo = cambiado.getCodigo();
        api.cambiarCodigo(comp.getId(), cambiado.getId()).andExpect(status().isOk());

        List<String> malos = List.of(datos.codigoUnico(), "K7M-4X0", "K7M4X", "K7M4XQZ", "", "   ",
                codigoBorrado, codigoViejo);
        String esperado = null;
        for (String malo : malos) {
            String cuerpo = cliente.consultar(malo).andExpect(status().isNotFound())
                    .andExpect(content().json(error("CODIGO_NO_VALIDO")))
                    .andReturn().getResponse().getContentAsString();
            if (esperado == null) {
                esperado = cuerpo;
            }
            assertThat(cuerpo).isEqualTo(esperado);
            cliente.unirse(malo, "Lucía", null, "4827").andExpect(status().isNotFound())
                    .andExpect(content().string(esperado));
        }
        cliente.consultar(null).andExpect(status().isNotFound())
                .andExpect(content().string(esperado));
    }

    // --- FINALIZADA (RF19) ---

    @Test
    void conLaCompeticionFinalizadaElCodigoDaEntradaCerradaSinDatosDelEquipo() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        String consulta = cliente.consultar(codigo).andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")))
                .andReturn().getResponse().getContentAsString();
        String union = cliente.unirse(codigo, "Lucía", null, "4827").andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")))
                .andReturn().getResponse().getContentAsString();

        assertThat(consulta).doesNotContain("Rocain", "equipo", "integrantes");
        assertThat(union).doesNotContain("Rocain", "equipo", "integrantes");
        assertThat(delEquipo(equipo)).isEmpty();
    }

    @Test
    void enEnCursoTambienSeEntra() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        cliente.consultar(codigo).andExpect(status().isOk());
        cliente.unirse(codigo, "Lucía", null, "4827").andExpect(status().isCreated());
    }

    // --- orden de RF34 ---

    @Test
    void siFallanVariasCondicionesSaleSoloLaPrimeraDelOrdenDeRf34() throws Exception {
        // equipo completo + nombre vacío -> EQUIPO_COMPLETO
        cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());
        cliente.unirse(codigo, "Marta", null, "8901").andExpect(status().isCreated());
        cliente.unirse(codigo, "", "XXXL", "0000").andExpect(status().isConflict())
                .andExpect(content().json(error("EQUIPO_COMPLETO")));

        // con plaza libre: nombre vacío + talla mala + PIN malo + nombre duplicado
        Equipo otro = datos.crearEquipoDirecto(comp, mixta, "Croquis", datos.codigoUnico());
        cliente.unirse(otro.getCodigo(), "Lucía", null, "4827").andExpect(status().isCreated());
        cliente.unirse(otro.getCodigo(), "", "XXXL", "12").andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        // talla mala + PIN trivial -> TALLA_INVALIDA
        cliente.unirse(otro.getCodigo(), "Marta", "XXXL", "1111").andExpect(status().isBadRequest())
                .andExpect(content().json(error("TALLA_INVALIDA")));
        // PIN mal formado + PIN trivial no coexisten; PIN malo + nombre duplicado -> PIN_INVALIDO
        cliente.unirse(otro.getCodigo(), "lucía", null, "12").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_INVALIDO")));
        // PIN trivial + nombre duplicado -> PIN_DEMASIADO_FACIL
        cliente.unirse(otro.getCodigo(), "lucía", null, "1111").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_DEMASIADO_FACIL")));
        // solo el nombre duplicado -> NOMBRE_PARTICIPANTE_DUPLICADO
        cliente.unirse(otro.getCodigo(), "lucía", null, "2580").andExpect(status().isConflict())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DUPLICADO")));
    }
}
