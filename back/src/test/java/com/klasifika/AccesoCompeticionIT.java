package com.klasifika;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.error.NegocioException;
import com.klasifika.service.AccesoCompeticion;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

/** RF15: una competición solo se lee desde su propia organización. */
@SpringBootTest
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class AccesoCompeticionIT {

    @Autowired private AccesoCompeticion acceso;
    @Autowired private DatosPrueba datos;

    @Test
    void cargaLaCompeticionDeLaPropiaOrganizacion() {
        Organizacion org = datos.crearOrganizacion("org");
        Competicion c = datos.crearCompeticion(org, "San Granito", LocalDate.of(2027, 6, 19));

        assertEquals(c.getId(), acceso.cargarParaLeer(org.getId(), c.getId()).getId());
    }

    @Test
    void laDeOtraOrganizacionYLaInexistenteDanElMismo404() {
        Organizacion org = datos.crearOrganizacion("org");
        Organizacion otra = datos.crearOrganizacion("otra");
        Competicion ajena = datos.crearCompeticion(otra, "Ajena", LocalDate.of(2027, 6, 19));

        NegocioException deOtra = assertThrows(NegocioException.class,
                () -> acceso.cargarParaLeer(org.getId(), ajena.getId()));
        NegocioException inexistente = assertThrows(NegocioException.class,
                () -> acceso.cargarParaLeer(org.getId(), -1L));

        assertEquals(HttpStatus.NOT_FOUND, deOtra.getEstado());
        assertEquals(inexistente.getCodigos(), deOtra.getCodigos());
        assertEquals("COMPETICION_NO_ENCONTRADA", deOtra.getCodigos().get(0));
    }
}
