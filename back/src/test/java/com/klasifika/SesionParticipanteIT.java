package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF20, RF21, RF29 y RF32: la sesión del participante y su convivencia con la del organizador. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class SesionParticipanteIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private String tokenOrganizador;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Equipo equipo;
    private String codigo;
    private ClienteParticipante cliente;
    private String tokenLucia;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        tokenOrganizador = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));
        api = new ClienteApi(mvc, tokenOrganizador);
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        cliente = new ClienteParticipante(mvc);
        tokenLucia = JSON.readTree(cliente.unirse(codigo, "Lucía", "M", "4827")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("tokenSesion").asText();
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private ResultActions listaDelOrganizador(String bearer) throws Exception {
        var peticion = get("/api/competiciones/" + comp.getId() + "/equipos");
        if (bearer != null) {
            peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearer);
        }
        return mvc.perform(peticion);
    }

    // --- sesión válida ---

    @Test
    void yoDevuelveLosDatosDeSuEquipoYSiPuedeEditar() throws Exception {
        cliente.yo(tokenLucia).andExpect(status().isOk())
                .andExpect(jsonPath("$.participanteId").isNumber())
                .andExpect(jsonPath("$.nombre").value("Lucía"))
                .andExpect(jsonPath("$.tallaCamiseta").value("M"))
                .andExpect(jsonPath("$.equipoId").value(equipo.getId()))
                .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$.competicionNombre").value(comp.getNombre()))
                .andExpect(jsonPath("$.organizacionNombre").value(org.getNombre()))
                .andExpect(jsonPath("$.estadoCompeticion").value("INSCRIPCION_ABIERTA"))
                .andExpect(jsonPath("$.integrantes.length()").value(1))
                .andExpect(jsonPath("$.integrantes[0].nombre").value("Lucía"))
                .andExpect(jsonPath("$.plazasLibres").value(1))
                .andExpect(jsonPath("$.edicionPermitida").value(true));
    }

    @Test
    void yoNoDevuelveNingunDatoSecreto() throws Exception {
        String cuerpo = cliente.yo(tokenLucia).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("hash", "Hash", "pin", "Pin", "token", "Token", "codigo");
    }

    @Test
    void trasCambiarElCodigoDelEquipoLaSesionSigueValiendo() throws Exception {
        api.cambiarCodigo(comp.getId(), equipo.getId()).andExpect(status().isOk());

        cliente.yo(tokenLucia).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lucía"));
    }

    @Test
    void unaSesionSinActividadSigueValiendoTrasTreintaDias() throws Exception {
        reloj.avanzar(Duration.ofDays(30));

        cliente.yo(tokenLucia).andExpect(status().isOk());
    }

    @Test
    void enLaBaseDeDatosLaSesionEsUnResumenDe64HexadecimalesDistintoDelToken() {
        Participante p = participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(equipo.getId()).get(0);

        assertThat(p.getHashTokenSesion()).matches("^[0-9a-f]{64}$").isNotEqualTo(tokenLucia);
    }

    @Test
    void elIdentificadorDeOtroEquipoEnLaPeticionNoCambiaNadaRf21() throws Exception {
        Equipo otro = datos.crearEquipoDirecto(comp, mixta, "Croquis", datos.codigoUnico());

        cliente.yo(tokenLucia).andExpect(status().isOk());
        mvc.perform(get("/api/participante/yo").param("equipoId", String.valueOf(otro.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLucia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.equipoId").value(equipo.getId()));
    }

    // --- sesión que deja de valer ---

    @Test
    void trasEliminarElEquipoLaSesionEsNoValida() throws Exception {
        api.eliminarEquipo(comp.getId(), equipo.getId()).andExpect(status().isNoContent());

        cliente.yo(tokenLucia).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    @Test
    void alPasarALaCompeticionAFinalizadaLaSesionEsSesionFinalizada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        cliente.yo(tokenLucia).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
        // el paso a FINALIZADA no borra el resumen: se comprueba al usarla (D8)
        assertThat(participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(equipo.getId()).get(0)
                .getHashTokenSesion()).isNotNull();
    }

    @Test
    void sinTokenConUnTokenInventadoOMalFormadoOConElJwtDelOrganizadorEsSesionNoValida() throws Exception {
        cliente.yo(null).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        // 43 caracteres del alfabeto, pero ninguna sesión lo tiene
        cliente.yo("A".repeat(43)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.yo("corto").andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        // un JWT firmado y válido, pero de organizador: no es una sesión de participante
        cliente.yo(tokenOrganizador).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.corregirYo(tokenOrganizador, "{\"nombre\":\"X\"}").andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    // --- RF32: la sesión de participante en las rutas del organizador ---

    @Test
    void laSesionDeParticipanteEnUnaRutaDelOrganizadorEsNoAutorizado() throws Exception {
        listaDelOrganizador(tokenLucia).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLucia))
                .andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
    }

    @Test
    void unaSesionYaNoValidaEnUnaRutaDelOrganizadorEsNoAutenticado() throws Exception {
        api.eliminarEquipo(comp.getId(), equipo.getId()).andExpect(status().isNoContent());

        listaDelOrganizador(tokenLucia).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("NO_AUTENTICADO")));
        listaDelOrganizador("A".repeat(43)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("NO_AUTENTICADO")));
    }

    @Test
    void unaSesionFinalizadaEnUnaRutaDelOrganizadorTambienEsNoAutenticado() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        listaDelOrganizador(tokenLucia).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("NO_AUTENTICADO")));
    }

    @Test
    void elJwtDelOrganizadorSigueFuncionandoComoAntes() throws Exception {
        listaDelOrganizador(tokenOrganizador).andExpect(status().isOk());
    }

    // --- las rutas públicas ignoran una cabecera sobrante ---

    @Test
    void unaCabeceraAuthorizationSobranteNoRompeLaEntrada() throws Exception {
        for (String sobrante : new String[] {tokenLucia, "A".repeat(43), tokenOrganizador, "basura"}) {
            mvc.perform(post("/api/entrada/consulta")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + sobrante)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"codigo\":\"" + codigo + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"));
        }
    }
}
