package com.klasifika;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Usuario;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF39: el inicio de sesión no distingue mayúsculas ni espacios de los extremos del usuario. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class LoginMayusculasIT {

    private static final String CREDENCIALES_INVALIDAS = "{\"codigos\":[\"CREDENCIALES_INVALIDAS\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private ObjectMapper json;

    private ResultActions login(String usuario, String contrasena) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("nombreUsuario", usuario, "contrasena", contrasena))));
    }

    @Test
    void uxiaConMayusculaYEspacioEntraComoUxia() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        String nombre = "uxia" + UUID.randomUUID().toString().substring(0, 8);
        Usuario uxia = datos.crearMonitor(org, nombre);

        for (String escrito : new String[] {nombre, nombre.toUpperCase(), "U" + nombre.substring(1) + " ",
                "  " + nombre.toUpperCase()}) {
            login(escrito, DatosPrueba.CONTRASENA_MONITOR).andExpect(status().isOk())
                    .andExpect(jsonPath("$.rol").value("MONITOR"))
                    .andExpect(jsonPath("$.nombreCompleto").value(uxia.getNombreCompleto()));
        }
    }

    @Test
    void contrasenaMalaYUsuarioInexistenteDanLaMismaRespuesta() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        String nombre = "uxia" + UUID.randomUUID().toString().substring(0, 8);
        datos.crearMonitor(org, nombre);

        // la contraseña sigue siendo exacta (con otras mayúsculas no vale)
        login(nombre.toUpperCase(), DatosPrueba.CONTRASENA_MONITOR.toUpperCase())
                .andExpect(status().isUnauthorized()).andExpect(content().string(CREDENCIALES_INVALIDAS));
        login("nadie-" + nombre, DatosPrueba.CONTRASENA_MONITOR)
                .andExpect(status().isUnauthorized()).andExpect(content().string(CREDENCIALES_INVALIDAS));
    }
}
