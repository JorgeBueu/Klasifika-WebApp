package com.klasifika.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EstadoCompeticionTest {

    @Test
    void siguienteSigueLaSecuenciaDeLosCuatroEstados() {
        assertEquals(EstadoCompeticion.INSCRIPCION_ABIERTA, EstadoCompeticion.BORRADOR.siguiente());
        assertEquals(EstadoCompeticion.EN_CURSO, EstadoCompeticion.INSCRIPCION_ABIERTA.siguiente());
        assertEquals(EstadoCompeticion.FINALIZADA, EstadoCompeticion.EN_CURSO.siguiente());
    }

    @Test
    void finalizadaNoTieneSiguiente() {
        assertNull(EstadoCompeticion.FINALIZADA.siguiente());
    }

    @Test
    void laConfiguracionSoloEsEditableEnBorradorEInscripcionAbierta() {
        assertTrue(EstadoCompeticion.BORRADOR.configuracionEditable());
        assertTrue(EstadoCompeticion.INSCRIPCION_ABIERTA.configuracionEditable());
        assertFalse(EstadoCompeticion.EN_CURSO.configuracionEditable());
        assertFalse(EstadoCompeticion.FINALIZADA.configuracionEditable());
    }

    @Test
    void laInscripcionSeGestionaEnInscripcionAbiertaYEnCurso() {
        assertFalse(EstadoCompeticion.BORRADOR.inscripcionAbierta());
        assertTrue(EstadoCompeticion.INSCRIPCION_ABIERTA.inscripcionAbierta());
        assertTrue(EstadoCompeticion.EN_CURSO.inscripcionAbierta());
        assertFalse(EstadoCompeticion.FINALIZADA.inscripcionAbierta());
    }

    @Test
    void elParticipanteSoloEditaEnInscripcionAbierta() {
        assertFalse(EstadoCompeticion.BORRADOR.edicionParticipante());
        assertTrue(EstadoCompeticion.INSCRIPCION_ABIERTA.edicionParticipante());
        assertFalse(EstadoCompeticion.EN_CURSO.edicionParticipante());
        assertFalse(EstadoCompeticion.FINALIZADA.edicionParticipante());
    }
}
