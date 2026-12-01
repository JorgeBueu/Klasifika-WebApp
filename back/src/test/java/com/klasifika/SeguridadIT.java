package com.klasifika;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF10, RF11 y RF12 (en el servidor): 401 y 403 con el formato propio. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class SeguridadIT {

    private static final String NO_AUTENTICADO = "{\"codigos\":[\"NO_AUTENTICADO\"]}";
    private static final String NO_AUTORIZADO = "{\"codigos\":[\"NO_AUTORIZADO\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JwtEncoder encoder;

    private ResultActions listar(String token) throws Exception {
        var peticion = get("/api/competiciones");
        if (token != null) {
            peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mvc.perform(peticion);
    }

    private String tokenDeOrganizador() {
        Organizacion org = datos.crearOrganizacion("org");
        return datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));
    }

    @Test
    void sinTokenDa401NoAutenticado() throws Exception {
        listar(null).andExpect(status().isUnauthorized()).andExpect(content().string(NO_AUTENTICADO));
    }

    @Test
    void tokenConLaFirmaManipuladaDa401() throws Exception {
        String[] partes = tokenDeOrganizador().split("\\.");
        // Se cambia un carácter del medio de la firma (el último puede ser solo relleno de base64)
        char[] firma = partes[2].toCharArray();
        firma[10] = firma[10] == 'A' ? 'B' : 'A';
        String manipulado = partes[0] + "." + partes[1] + "." + new String(firma);

        listar(manipulado).andExpect(status().isUnauthorized()).andExpect(content().string(NO_AUTENTICADO));
    }

    @Test
    void tokenConElPayloadManipuladoDa401() throws Exception {
        // Un MONITOR intenta hacerse pasar por ORGANIZADOR editando el payload y dejando la firma
        Organizacion org = datos.crearOrganizacion("org");
        String token = datos.token(datos.crearUsuario(org, Rol.MONITOR, true, "clave"));
        String[] partes = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        assertTrue(payload.contains("\"MONITOR\""));
        String falso = Base64.getUrlEncoder().withoutPadding().encodeToString(
                payload.replace("MONITOR", "ORGANIZADOR").getBytes(StandardCharsets.UTF_8));

        listar(partes[0] + "." + falso + "." + partes[2])
                .andExpect(status().isUnauthorized()).andExpect(content().string(NO_AUTENTICADO));
    }

    @Test
    void tokenCaducadoDa401() throws Exception {
        Organizacion org = datos.crearOrganizacion("org");
        Usuario u = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        // Firmado con el mismo secreto, pero emitido hace 13 h y caducado hace 1 h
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

        listar(caducado).andExpect(status().isUnauthorized()).andExpect(content().string(NO_AUTENTICADO));
    }

    @Test
    void unMonitorAutenticadoDa403NoAutorizado() throws Exception {
        Organizacion org = datos.crearOrganizacion("org");
        String token = datos.token(datos.crearUsuario(org, Rol.MONITOR, true, "clave"));

        listar(token).andExpect(status().isForbidden()).andExpect(content().string(NO_AUTORIZADO));
    }

    @Test
    void unOrganizadorAutenticadoEntra() throws Exception {
        listar(tokenDeOrganizador()).andExpect(status().isOk());
    }

    @Test
    void noExisteEndpointDeLogoutEnElServidor() throws Exception {
        // Cerrar sesión es borrar el token en el cliente (RF12): el servidor no tiene nada que ofrecer
        String token = tokenDeOrganizador();
        mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().is4xxClientError());
        // y el token sigue siendo válido hasta que caduque
        listar(token).andExpect(status().isOk());
    }
}
