package com.klasifika.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.klasifika.dto.MonitorDto;
import com.klasifika.dto.MonitorRequest;
import com.klasifika.entity.Usuario;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.OrganizacionRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.ResultadoRepository;
import com.klasifika.repository.UsuarioRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

/** RF2: validación del alta de monitor (sin base de datos: repositorios simulados). */
class MonitorValidacionTest {

    private UsuarioRepository usuarios;
    private PasswordEncoder encoder;
    private MonitorService servicio;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        encoder = mock(PasswordEncoder.class);
        when(encoder.encode(any())).thenReturn("hash");
        when(usuarios.saveAndFlush(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        servicio = new MonitorService(usuarios, mock(OrganizacionRepository.class),
                mock(PruebaRepository.class), mock(ResultadoRepository.class), mock(AccesoCompeticion.class),
                encoder);
    }

    private List<String> codigosAlCrear(String usuario, String nombre, String contrasena) {
        NegocioException e = assertThrows(NegocioException.class,
                () -> servicio.crear(1L, new MonitorRequest(usuario, nombre, contrasena)));
        return e.getCodigos();
    }

    @Test
    void contrasenaDeSieteCaracteresEsCorta() {
        assertEquals(List.of(CodigoError.CONTRASENA_DEMASIADO_CORTA), codigosAlCrear("uxia", "Uxía", "1234567"));
    }

    @Test
    void contrasenaDeOchoCaracteresYDe72Valen() {
        servicio.crear(1L, new MonitorRequest("uxia", "Uxía", "12345678"));
        servicio.crear(1L, new MonitorRequest("brais", "Brais", "a".repeat(72)));
        verify(usuarios, times(2)).saveAndFlush(any(Usuario.class));
    }

    @Test
    void contrasenaDe73BytesEsLarga() {
        assertEquals(List.of(CodigoError.CONTRASENA_DEMASIADO_LARGA),
                codigosAlCrear("uxia", "Uxía", "a".repeat(73)));
    }

    @Test
    void setentaCaracteresConEnesYTildesQuePasanDe72BytesSonLargos() {
        String contrasena = "ñáéíóú".repeat(11) + "abcd";   // 70 caracteres, 6 * 11 * 2 + 4 = 136 bytes
        assertEquals(70, contrasena.length());
        assertEquals(List.of(CodigoError.CONTRASENA_DEMASIADO_LARGA), codigosAlCrear("uxia", "Uxía", contrasena));
    }

    @Test
    void sesentaYNueveCaracteresConUnaEneQueSuman70BytesValen() {
        servicio.crear(1L, new MonitorRequest("uxia", "Uxía", "a".repeat(68) + "ñ"));
        verify(usuarios).saveAndFlush(any(Usuario.class));
    }

    @Test
    void contrasenaNulaEsCorta() {
        assertEquals(List.of(CodigoError.CONTRASENA_DEMASIADO_CORTA), codigosAlCrear("uxia", "Uxía", null));
    }

    @Test
    void usuarioNombreYContrasenaMalosDevuelvenLosTresCodigosJuntosYEnOrden() {
        assertEquals(List.of(CodigoError.USUARIO_VACIO, CodigoError.NOMBRE_MONITOR_VACIO,
                CodigoError.CONTRASENA_DEMASIADO_CORTA), codigosAlCrear("  ", "", "1234567"));
    }

    @Test
    void usuarioDeMasDe50YNombreDeMasDe100SonDemasiadoLargos() {
        assertEquals(List.of(CodigoError.USUARIO_DEMASIADO_LARGO, CodigoError.NOMBRE_MONITOR_DEMASIADO_LARGO),
                codigosAlCrear("u".repeat(51), "n".repeat(101), "12345678"));
    }

    @Test
    void usuarioDe50YNombreDe100ValenTrasRecortar() {
        servicio.crear(1L, new MonitorRequest(" " + "u".repeat(50) + " ", " " + "n".repeat(100) + " ", "12345678"));
        verify(usuarios).saveAndFlush(any(Usuario.class));
    }

    @Test
    void recortarQuitaSoloEspaciosAsciiComoElTrimDeSql() {
        assertEquals("Uxia", MonitorService.recortar("  Uxia  "));
        assertEquals("", MonitorService.recortar("   "));
        assertEquals("", MonitorService.recortar(null));
        // tabulador, salto de línea y espacio duro (U+00A0) NO los quita el trim() de SQL, así que tampoco aquí
        assertEquals("\tUxia\n", MonitorService.recortar(" \tUxia\n "));
        assertEquals(" Uxia ", MonitorService.recortar(" Uxia "));
    }

    @Test
    void usuarioYNombreSeGuardanRecortadosYLaContrasenaSinRecortar() {
        MonitorDto dto = servicio.crear(1L, new MonitorRequest("  Uxia ", " Uxía Pérez  ", " clave 123 "));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(guardado.capture());
        assertEquals("Uxia", guardado.getValue().getNombreUsuario());
        assertEquals("Uxía Pérez", guardado.getValue().getNombreCompleto());
        verify(encoder).encode(" clave 123 ");
        assertEquals("Uxia", dto.nombreUsuario());
        assertEquals("Uxía Pérez", dto.nombreCompleto());
    }
}
