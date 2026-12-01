package com.klasifika;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** RF6 a RF9: login con JWT. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class AuthIT {

    private static final String CREDENCIALES_INVALIDAS = "{\"codigos\":[\"CREDENCIALES_INVALIDAS\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtDecoder decoder;
    @Autowired private JwtEncoder encoder;
    @Autowired private ObjectMapper json;

    private String cuerpo(String usuario, String contrasena) throws Exception {
        return json.writeValueAsString(Map.of("nombreUsuario", usuario, "contrasena", contrasena));
    }

    @Test
    void loginCorrectoDevuelveUnTokenDe12HorasConOrganizacionYRol() throws Exception {
        Organizacion org = datos.crearOrganizacion("org");
        Usuario u = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave-buena");

        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(u.getNombreUsuario(), "clave-buena")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ORGANIZADOR"))
                .andExpect(jsonPath("$.nombreCompleto").value("Usuario de prueba"))
                .andReturn();

        JsonNode resp = json.readTree(r.getResponse().getContentAsString());
        Jwt jwt = decoder.decode(resp.get("token").asText());
        assertEquals(org.getId(), ((Number) jwt.getClaim("organizacion_id")).longValue());
        assertEquals("ORGANIZADOR", jwt.getClaimAsString("rol"));
        assertEquals(String.valueOf(u.getId()), jwt.getSubject());
        assertEquals(Duration.ofHours(12), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
        assertEquals(jwt.getExpiresAt(), Instant.parse(resp.get("expiraEn").asText()));
    }

    @Test
    void loginCorrectoFuncionaAunqueLlegueUnJwtCaducadoEnLaCabeceraAuthorization() throws Exception {
        Organizacion org = datos.crearOrganizacion("org");
        Usuario u = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave-buena");
        // Token de ayer: firmado con el mismo secreto, emitido hace 13 h y caducado hace 1 h
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(u.getId()))
                .claim("organizacion_id", org.getId())
                .claim("rol", "ORGANIZADOR")
                .issuedAt(ahora.minus(Duration.ofHours(13)))
                .expiresAt(ahora.minus(Duration.ofHours(1)))
                .build();
        String caducado = encoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + caducado)
                        .content(cuerpo(u.getNombreUsuario(), "clave-buena")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void usuarioInexistenteContrasenaMalaYCuentaInactivaDanLaMismaRespuesta() throws Exception {
        Organizacion org = datos.crearOrganizacion("org");
        Usuario activo = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave-buena");
        Usuario inactivo = datos.crearUsuario(org, Rol.ORGANIZADOR, false, "clave-buena");

        String[][] casos = {
                {"no-existe-nadie", "clave-buena"},
                {activo.getNombreUsuario(), "clave-mala"},
                {inactivo.getNombreUsuario(), "clave-buena"}   // contraseña correcta, pero cuenta inactiva
        };
        for (String[] c : casos) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo(c[0], c[1])))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().string(CREDENCIALES_INVALIDAS));
        }
    }

    @Test
    void enLaBaseDeDatosSoloSeGuardaElHash() {
        Organizacion org = datos.crearOrganizacion("org");
        Usuario u = datos.crearUsuario(org, Rol.MONITOR, true, "clave-buena");

        String hash = jdbc.queryForObject("SELECT hash_contrasena FROM usuario WHERE id = ?",
                String.class, u.getId());
        assertNotEquals("clave-buena", hash);
        assertTrue(hash.startsWith("$2"), "Debería ser un hash BCrypt");
    }
}
