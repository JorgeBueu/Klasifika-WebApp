package com.klasifika.service;

import com.klasifika.dto.ResultadosRequest;
import com.klasifika.dto.ResultadosRequest.ResultadoItem;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.NivelPuntuacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.Resultado;
import com.klasifika.entity.Usuario;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.PuntuacionRepository;
import com.klasifika.repository.ResultadoRepository;
import com.klasifika.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Parte común del registro de resultados (RF10 a RF15), que usan los tres perfiles (participante,
 * monitor y organizador). Cada servicio de perfil hace sus propias comprobaciones, en su orden de
 * errores (RF33), y después le pasa entidades ya validadas. Aquí no hay transacción propia: se
 * une a la del servicio que llama, que ya tiene tomado el bloqueo de la fila de COMPETICION (D3);
 * ese bloqueo es lo que evita dos filas para el mismo participante y prueba (RF13) y lo que
 * ordena el registro frente a "Finalizar" (RF10).
 */
@Component
public class RegistroResultados {

    private final ResultadoRepository resultados;
    private final PuntuacionRepository puntuaciones;
    private final UsuarioRepository usuarios;
    private final ParticipanteRepository participantes;
    private final PruebaRepository pruebas;
    private final Clock reloj;
    private final ApplicationEventPublisher eventos;

    public RegistroResultados(ResultadoRepository resultados, PuntuacionRepository puntuaciones,
                              UsuarioRepository usuarios, ParticipanteRepository participantes,
                              PruebaRepository pruebas, Clock reloj,
                              ApplicationEventPublisher eventos) {
        this.resultados = resultados;
        this.puntuaciones = puntuaciones;
        this.usuarios = usuarios;
        this.participantes = participantes;
        this.pruebas = pruebas;
        this.reloj = reloj;
        this.eventos = eventos;
    }

    /** RF11: la prueba tiene que ser de la competición; una de otra se trata como inexistente. */
    public Prueba prueba(Competicion c, Long pruebaId) {
        return pruebas.findByIdAndCompeticionId(pruebaId, c.getId())
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, CodigoError.PRUEBA_NO_ENCONTRADA));
    }

    /** RF15: un participante de la competición (ha entrado); si no, PARTICIPANTE_NO_ENCONTRADO. */
    public Participante participante(Competicion c, Long participanteId) {
        if (participanteId == null) {
            throw new NegocioException(HttpStatus.NOT_FOUND, CodigoError.PARTICIPANTE_NO_ENCONTRADO);
        }
        return participantes.findByIdAndEquipoCompeticionId(participanteId, c.getId())
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.PARTICIPANTE_NO_ENCONTRADO));
    }

    /**
     * RF27, RF31 (T-8): el envío del monitor o del organizador, todo o nada. Primero se validan
     * todos los participantes, después todos los niveles y solo entonces se escribe, así que un fallo
     * en cualquiera deja la base de datos como estaba. Lista vacía o ausente: PETICION_INVALIDA.
     *
     * @param autorId el usuario que registra (monitor u organizador)
     */
    public void registrarLote(Competicion c, Prueba prueba, ResultadosRequest req, Long autorId) {
        List<ResultadoItem> items = req == null ? null : req.resultados();
        if (items == null || items.isEmpty()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PETICION_INVALIDA);
        }
        List<Participante> personas = new ArrayList<>();
        for (ResultadoItem item : items) {
            personas.add(participante(c, item == null ? null : item.participanteId()));
        }
        List<Puntuacion> niveles = new ArrayList<>();
        for (ResultadoItem item : items) {
            niveles.add(nivel(c, prueba, item.etiqueta()));
        }
        for (int i = 0; i < items.size(); i++) {
            registrar(prueba, personas.get(i), niveles.get(i), autorId);
        }
    }

    /** RF28, RF31: borrado de un participante de la competición; primero se comprueba que existe. */
    public void borrarDe(Competicion c, Prueba prueba, Long participanteId) {
        borrar(prueba, participante(c, participanteId));
    }

    /** RF10: los resultados solo se admiten (y se consultan) con la competición EN_CURSO. */
    public void comprobarEnCurso(Competicion c) {
        if (c.getEstado() != EstadoCompeticion.EN_CURSO) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.RESULTADOS_CERRADOS);
        }
    }

    /**
     * RF11: el nivel por su clave. Tiene que ser uno de los 11 conocidos, del tipo de la prueba y
     * existir en esta competición (con 3 intentos no hay BLOQUE_INTENTO_4). Si no, NIVEL_NO_VALIDO.
     */
    public Puntuacion nivel(Competicion c, Prueba prueba, String etiqueta) {
        Optional<NivelPuntuacion> conocido = etiqueta == null ? Optional.empty() : NivelPuntuacion.desde(etiqueta);
        if (conocido.isEmpty() || conocido.get().getTipo() != prueba.getTipo()) {
            throw nivelNoValido();
        }
        return puntuaciones.findByCompeticionIdAndEtiqueta(c.getId(), etiqueta)
                .orElseThrow(RegistroResultados::nivelNoValido);
    }

    /**
     * RF13: crea el resultado; si ya hay uno con otro nivel lo sustituye (nuevo nivel, fecha y
     * autor); si ya tiene ese mismo nivel no cambia nada (ni fecha ni autor) y nunca borra.
     *
     * @param autorId el usuario que registra (monitor u organizador); null = el propio participante
     */
    public void registrar(Prueba prueba, Participante participante, Puntuacion nivel, Long autorId) {
        Optional<Resultado> actual = resultados.findByParticipanteIdAndPruebaId(participante.getId(),
                prueba.getId());
        if (actual.isPresent()) {
            Resultado r = actual.get();
            if (r.getPuntuacion().getId().equals(nivel.getId())) {
                return;
            }
            r.cambiar(nivel, autor(autorId), Instant.now(reloj));
            resultados.saveAndFlush(r);
            avisar(prueba, participante);
            return;
        }
        resultados.saveAndFlush(new Resultado(participante, prueba, nivel, autor(autorId), Instant.now(reloj)));
        avisar(prueba, participante);
    }

    /** RF14: borrado propio, distinto del registro. Si no hay resultado, RESULTADO_NO_ENCONTRADO. */
    public void borrar(Prueba prueba, Participante participante) {
        Resultado r = resultados.findByParticipanteIdAndPruebaId(participante.getId(), prueba.getId())
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.RESULTADO_NO_ENCONTRADO));
        resultados.delete(r);
        resultados.flush();
        avisar(prueba, participante);
    }

    /**
     * Spec 009, T-5: cambió la clasificación; los canales avisarán tras el commit (nunca si hay
     * rollback). Spec 010 (P9): con el equipo de quien cambió, para el canal del participante.
     */
    private void avisar(Prueba prueba, Participante participante) {
        eventos.publishEvent(CambioCompeticion.cambio(prueba.getCompeticion(), participante.getEquipo().getId()));
    }

    private Usuario autor(Long autorId) {
        return autorId == null ? null : usuarios.getReferenceById(autorId);
    }

    private static NegocioException nivelNoValido() {
        return new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.NIVEL_NO_VALIDO);
    }
}
