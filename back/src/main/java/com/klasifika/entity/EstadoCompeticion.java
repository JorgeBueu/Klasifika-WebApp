package com.klasifika.entity;

/** Ciclo de vida de una competición: BORRADOR -> INSCRIPCION_ABIERTA -> EN_CURSO -> FINALIZADA. */
public enum EstadoCompeticion {
    BORRADOR,
    INSCRIPCION_ABIERTA,
    EN_CURSO,
    FINALIZADA;

    /** Único estado al que se puede avanzar desde este (null si ya es FINALIZADA). */
    public EstadoCompeticion siguiente() {
        return switch (this) {
            case BORRADOR -> INSCRIPCION_ABIERTA;
            case INSCRIPCION_ABIERTA -> EN_CURSO;
            case EN_CURSO -> FINALIZADA;
            case FINALIZADA -> null;
        };
    }

    /** La configuración se bloquea al pasar a EN_CURSO. */
    public boolean configuracionEditable() {
        return this == BORRADOR || this == INSCRIPCION_ABIERTA;
    }

    /** Se pueden gestionar equipos y entrar con el código (RF6, RF19). */
    public boolean inscripcionAbierta() {
        return this == INSCRIPCION_ABIERTA || this == EN_CURSO;
    }

    /** El participante solo corrige sus propios datos mientras la inscripción está abierta (RF30). */
    public boolean edicionParticipante() {
        return this == INSCRIPCION_ABIERTA;
    }
}
