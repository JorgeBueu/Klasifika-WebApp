package com.klasifika.service;

import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.BienvenidaDto;
import com.klasifika.dto.ParticipanteRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.ParticipanteRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones del participante con su sesión (RF21, RF29, RF30). Siempre actúan sobre el
 * participante de la sesión: ninguna recibe un id del cliente. Orden de comprobaciones (RF34):
 * SESION_NO_VALIDA -> SESION_FINALIZADA -> EDICION_PARTICIPANTE_CERRADA -> nombre -> talla ->
 * nombre duplicado. Spec 010 (RF17): en el periodo de solo lectura de FINALIZADA la bienvenida
 * responde 200 (el cliente la usa para la cabecera) y corregir los datos da EDICION_PARTICIPANTE_CERRADA;
 * SESION_FINALIZADA solo sale pasado el plazo.
 */
@Service
public class ParticipanteService {

    private final AccesoCompeticion acceso;
    private final ParticipanteRepository participantes;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ParticipanteService(AccesoCompeticion acceso, ParticipanteRepository participantes,
                               ApplicationEventPublisher eventos, Clock reloj) {
        this.acceso = acceso;
        this.participantes = participantes;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    /** Bienvenida del participante de la sesión. El filtro de seguridad ya comprobó la sesión. */
    @Transactional(readOnly = true)
    public BienvenidaDto bienvenida(ParticipanteSesion sesion) {
        Participante p = participantes.findById(sesion.participanteId())
                .orElseThrow(ParticipanteService::sesionNoValida);
        PlazoLectura.comprobarSesion(p.getEquipo().getCompeticion(), reloj);
        return DatosParticipante.bienvenida(p, delEquipo(p));
    }

    /**
     * RF30: el participante corrige su nombre y su talla. El filtro de seguridad comprobó la
     * sesión fuera de esta transacción, así que aquí se vuelve a comprobar con el bloqueo de la
     * competición tomado (D6): entre una cosa y otra pudo cambiar el PIN, eliminarse al
     * participante o finalizar la competición.
     */
    @Transactional
    public BienvenidaDto corregirDatos(ParticipanteSesion sesion, ParticipanteRequest req) {
        Competicion c = acceso.bloquear(sesion.competicionId())
                .orElseThrow(ParticipanteService::sesionNoValida);
        Participante p = participantes.findById(sesion.participanteId())
                .filter(x -> sesion.resumenSesion().equals(x.getHashTokenSesion()))
                .orElseThrow(ParticipanteService::sesionNoValida);
        PlazoLectura.comprobarSesion(c, reloj);
        if (!c.getEstado().edicionParticipante()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.EDICION_PARTICIPANTE_CERRADA);
        }

        // En individual (spec 004, RF12) el nombre solo lo cambia la organización: se ignora
        boolean individual = c.getPersonasPorEquipo() == 1;
        String nombre = individual ? p.getNombre()
                : DatosParticipante.validarNombre(req == null ? null : req.nombre());
        TallaCamiseta talla = DatosParticipante.validarTalla(req == null ? null : req.tallaCamiseta());
        // el propio participante no cuenta como duplicado de sí mismo ("lucía" -> "Lucía")
        if (!individual && participantes.existsNombreEnEquipo(p.getEquipo().getId(), nombre, p.getId())) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.NOMBRE_PARTICIPANTE_DUPLICADO);
        }
        p.setNombre(nombre);
        p.setTallaCamiseta(talla);
        participantes.saveAndFlush(p);
        // Spec 009, T-5 (D33): avisa siempre, aunque solo cambie la talla (no se compara el antes y el después)
        eventos.publishEvent(CambioCompeticion.cambio(c, p.getEquipo().getId()));
        return DatosParticipante.bienvenida(p, delEquipo(p));
    }

    private List<Participante> delEquipo(Participante p) {
        return participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(p.getEquipo().getId());
    }

    private static NegocioException sesionNoValida() {
        return new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.SESION_NO_VALIDA);
    }
}
