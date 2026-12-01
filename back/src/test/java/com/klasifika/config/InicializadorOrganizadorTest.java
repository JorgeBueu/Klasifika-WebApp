package com.klasifika.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.OrganizacionRepository;
import com.klasifika.repository.UsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** RF4 y RF5: sin Spring, con repositorios simulados. */
class InicializadorOrganizadorTest {

    private OrganizacionRepository organizaciones;
    private UsuarioRepository usuarios;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void preparar() {
        organizaciones = mock(OrganizacionRepository.class);
        usuarios = mock(UsuarioRepository.class);
        Organizacion bonobo = mock(Organizacion.class);
        when(bonobo.getId()).thenReturn(1L);
        when(organizaciones.findByNombre("Bonobo")).thenReturn(Optional.of(bonobo));
    }

    private InicializadorOrganizador con(String usuario, String password) {
        return new InicializadorOrganizador(organizaciones, usuarios, encoder, usuario, password);
    }

    private void bonoboSinOrganizador() {
        when(usuarios.existsByOrganizacionIdAndRol(1L, Rol.ORGANIZADOR)).thenReturn(false);
    }

    @Test
    void creaElOrganizadorSiBonoboNoTieneNinguno() throws Exception {
        bonoboSinOrganizador();

        con("jorge", "clave-secreta").run(null);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(captor.capture());
        Usuario creado = captor.getValue();
        assertEquals("jorge", creado.getNombreUsuario());
        assertEquals(Rol.ORGANIZADOR, creado.getRol());
        assertTrue(creado.isActivo());
        assertEquals("Organización Bonobo", creado.getNombreCompleto());
    }

    @Test
    void guardaSoloElHashNuncaLaContrasena() throws Exception {
        bonoboSinOrganizador();

        con("jorge", "clave-secreta").run(null);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(captor.capture());
        String hash = captor.getValue().getHashContrasena();
        assertNotEquals("clave-secreta", hash);
        assertTrue(encoder.matches("clave-secreta", hash));
    }

    @Test
    void noHaceNadaNiExigeVariablesSiYaExisteUnOrganizador() throws Exception {
        when(usuarios.existsByOrganizacionIdAndRol(1L, Rol.ORGANIZADOR)).thenReturn(true);

        con("", "").run(null);   // variables vacías: no debe fallar

        verify(usuarios, never()).save(any());
    }

    @Test
    void fallaSiFaltaElUsuario() {
        bonoboSinOrganizador();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> con("", "clave").run(null));
        assertEquals("Falta la variable de entorno KLASIFIKA_ADMIN_USUARIO", e.getMessage());
        verify(usuarios, never()).save(any());
    }

    @Test
    void fallaSiFaltaLaContrasena() {
        bonoboSinOrganizador();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> con("jorge", "").run(null));
        assertEquals("Falta la variable de entorno KLASIFIKA_ADMIN_PASSWORD", e.getMessage());
        verify(usuarios, never()).save(any());
    }

    @Test
    void fallaSiElUsuarioTieneMasDe50Caracteres() {
        bonoboSinOrganizador();
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> con("u".repeat(51), "clave").run(null));
        assertEquals("KLASIFIKA_ADMIN_USUARIO supera 50 caracteres", e.getMessage());
        verify(usuarios, never()).save(any());
    }

    @Test
    void aceptaUnUsuarioDeExactamente50Caracteres() throws Exception {
        bonoboSinOrganizador();
        con("u".repeat(50), "clave").run(null);
        verify(usuarios).save(any(Usuario.class));
    }
}
