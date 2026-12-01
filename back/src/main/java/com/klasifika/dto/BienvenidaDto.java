package com.klasifika.dto;

import java.util.List;

/**
 * Pantalla de bienvenida del participante: su equipo y sus datos. Sin PIN, resúmenes ni contadores.
 * {@code clasificacionOculta} (spec 010, D38) dice si el cliente debe mantener el canal en FINALIZADA.
 */
public record BienvenidaDto(Long participanteId, String nombre, String tallaCamiseta, Long equipoId,
                            String equipoNombre, String categoriaNombre, String competicionNombre,
                            String organizacionNombre, String estadoCompeticion,
                            List<IntegranteDto> integrantes, int plazasLibres,
                            boolean edicionPermitida, int personasPorEquipo,
                            boolean clasificacionOculta) {
}
