package com.klasifika.directo;

import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.service.PlazoLectura;
import java.time.Clock;
import org.springframework.stereotype.Component;

/**
 * Spec 010, P11 (RF14): ¿sigue valiendo una sesión de participante? El canal lo pregunta antes de
 * cada aviso y en cada latido, porque el filtro de seguridad solo comprueba la sesión al abrir. Es
 * la misma regla del filtro ({@code SesionParticipanteProvider}): el resumen del token tiene que
 * seguir en PARTICIPANTE (una nueva entrada, un PIN restablecido o una baja lo cambian o lo borran)
 * y, en FINALIZADA, el periodo de solo lectura tiene que seguir vigente.
 */
@Component
public class SesionesVigentes {

    private final ParticipanteRepository participantes;
    private final Clock reloj;

    public SesionesVigentes(ParticipanteRepository participantes, Clock reloj) {
        this.participantes = participantes;
        this.reloj = reloj;
    }

    /** Una consulta ligera sobre el índice único del resumen. */
    public boolean vigente(String resumenSesion) {
        return participantes.buscarSesion(resumenSesion)
                .map(s -> s.estadoCompeticion() != EstadoCompeticion.FINALIZADA
                        || PlazoLectura.vigente(s.estadoCompeticion(), s.fechaFin(), reloj.instant()))
                .orElse(false);
    }
}
