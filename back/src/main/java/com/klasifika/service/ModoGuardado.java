package com.klasifika.service;

/**
 * Los tres botones que guardan la configuración. Cada uno tiene su ruta, así el modo no depende
 * de un campo del cuerpo que se pueda olvidar (D2).
 */
public enum ModoGuardado {
    /** "Gardar borrador": solo vale con la competición en BORRADOR. */
    BORRADOR,
    /** "Gardar" de "Editar competición": vale en BORRADOR e INSCRIPCION_ABIERTA. */
    EDICION,
    /** "Abrir inscricións": solo desde BORRADOR; guarda y pasa a INSCRIPCION_ABIERTA. */
    ABRIR_INSCRIPCION
}
