package com.klasifika.service;

import com.klasifika.dto.CategoriaDto;
import com.klasifika.dto.EquipoDto;
import com.klasifika.dto.EquipoRequest;
import com.klasifika.dto.ListaEquiposDto;
import com.klasifika.dto.ParticipanteOrgDto;
import com.klasifika.dto.ParticipanteRequest;
import com.klasifika.dto.PinTemporalDto;
import com.klasifika.dto.RecuentoResultadosDto;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.Participante;
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.ResultadoRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Equipos desde el punto de vista del organizador (spec 002). Orden de comprobaciones (RF34):
 * 1) la competición existe y es mía (404), 2) el equipo existe (404), 3) la inscripción está
 * abierta (409), 4) la entrada es válida (400 / 404 de categoría), 5) no hay duplicado (409).
 * Todas las operaciones que escriben toman el bloqueo de la fila de la competición (D5).
 */
@Service
public class InscripcionService {

    private static final int MAX_NOMBRE = 50;
    private static final int INTENTOS_CODIGO = 10;

    private final AccesoCompeticion acceso;
    private final CategoriaRepository categorias;
    private final EquipoRepository equipos;
    private final ParticipanteRepository participantes;
    private final ResultadoRepository resultados;
    private final GeneradorCodigoEquipo generador;
    private final GeneradorPin generadorPin;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher eventos;

    public InscripcionService(AccesoCompeticion acceso, CategoriaRepository categorias,
                              EquipoRepository equipos, ParticipanteRepository participantes,
                              ResultadoRepository resultados, GeneradorCodigoEquipo generador,
                              GeneradorPin generadorPin, PasswordEncoder encoder,
                              ApplicationEventPublisher eventos) {
        this.acceso = acceso;
        this.categorias = categorias;
        this.equipos = equipos;
        this.participantes = participantes;
        this.resultados = resultados;
        this.generador = generador;
        this.generadorPin = generadorPin;
        this.encoder = encoder;
        this.eventos = eventos;
    }

    /** Spec 009, T-5 (D33): algo de la clasificación o la ficha cambió; el canal avisa tras el commit. */
    private void avisar(Competicion c, Long equipoId) {
        eventos.publishEvent(CambioCompeticion.cambio(c, equipoId));
    }

    /** La lista se puede leer en cualquier estado (RF6). Dos consultas, sin N+1 (D14). */
    @Transactional(readOnly = true)
    public ListaEquiposDto listar(Long organizacionId, Long competicionId) {
        Competicion c = acceso.cargarParaLeer(organizacionId, competicionId);

        Map<Long, List<ParticipanteOrgDto>> porEquipo = new HashMap<>();
        for (Participante p : participantes
                .findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(competicionId)) {
            porEquipo.computeIfAbsent(p.getEquipo().getId(), k -> new ArrayList<>())
                    .add(aDto(p));
        }
        List<EquipoDto> lista = equipos.listarConCategoria(competicionId).stream()
                .map(e -> aDto(e, porEquipo.getOrDefault(e.getId(), List.of())))
                .toList();
        List<CategoriaDto> cats = categorias.findByCompeticionIdOrderByIdAsc(competicionId).stream()
                .map(cat -> new CategoriaDto(cat.getId(), cat.getNombre()))
                .toList();
        return new ListaEquiposDto(c.getId(), c.getNombre(), c.getEstado().name(),
                c.getPersonasPorEquipo(), lista.size(), cats, lista);
    }

    /** RF1 a RF4 y RF7: el equipo nace sin pagar y con un código nuevo. */
    @Transactional
    public EquipoDto crearEquipo(Long organizacionId, Long competicionId, EquipoRequest req) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        acceso.comprobarInscripcion(c);
        String nombre = validarNombre(req);
        Categoria categoria = buscarCategoria(competicionId, req);
        comprobarDuplicado(competicionId, nombre, null);
        // saveAndFlush manda el INSERT ya: un choque con un índice único salta aquí
        Equipo e = equipos.saveAndFlush(new Equipo(c, categoria, nombre, nuevoCodigoLibre()));
        avisar(c, e.getId());
        return aDto(e, List.of());
    }

    /**
     * RF22: cambia nombre y categoría; el código no se toca. En individual (spec 004, RF8) la
     * inscripción es la persona: el mismo "Editar" cambia también el nombre y la talla del
     * participante, todo o nada. Orden: ... -> nombre -> categoría -> talla -> pendiente -> duplicado.
     */
    @Transactional
    public EquipoDto editarEquipo(Long organizacionId, Long competicionId, Long equipoId,
                                  EquipoRequest req) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        acceso.comprobarInscripcion(c);
        String nombre = validarNombre(req);
        Categoria categoria = buscarCategoria(competicionId, req);
        if (!individual(c)) {
            comprobarDuplicado(competicionId, nombre, e.getId());
            e.setNombre(nombre);
            e.setCategoria(categoria);
            equipos.saveAndFlush(e);
            avisar(c, e.getId());
            return aDto(e, participantesDe(e));
        }
        // individual: a lo sumo un participante; sin él la persona aún no ha entrado
        Optional<Participante> persona = participantes
                .findByEquipoIdOrderByFechaAltaAscIdAsc(e.getId()).stream().findFirst();
        TallaCamiseta talla = DatosParticipante.validarTalla(req.tallaCamiseta());
        if (persona.isEmpty() && talla != null) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.PARTICIPANTE_PENDIENTE);
        }
        comprobarDuplicado(competicionId, nombre, e.getId());
        e.setNombre(nombre);
        e.setCategoria(categoria);
        equipos.saveAndFlush(e);
        if (persona.isPresent()) {
            Participante p = persona.get();
            p.setNombre(nombre);
            p.setTallaCamiseta(talla);
            participantes.saveAndFlush(p);
        }
        avisar(c, e.getId());
        return aDto(e, participantesDe(e));
    }

    /**
     * RF22: se borran antes sus participantes (D13); desaparecen el código y sus sesiones. Y antes
     * que ellos, sus resultados (spec 005, RF35), en la misma transacción y con el bloqueo de la
     * competición: un registro simultáneo o se guarda antes y se borra con ellos, o se rechaza.
     */
    @Transactional
    public void eliminarEquipo(Long organizacionId, Long competicionId, Long equipoId) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        acceso.comprobarInscripcion(c);
        resultados.borrarDeEquipo(e.getId());
        participantes.borrarDelEquipo(e.getId());
        equipos.delete(e);
        equipos.flush();
        avisar(c, e.getId());
    }

    /** RF41: código nuevo; el anterior deja de valer. No toca sesiones ni PIN. */
    @Transactional
    public EquipoDto cambiarCodigo(Long organizacionId, Long competicionId, Long equipoId) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        acceso.comprobarInscripcion(c);
        e.cambiarCodigo(nuevoCodigoLibre());
        return aDto(equipos.saveAndFlush(e), participantesDe(e));
    }

    /**
     * Genera códigos hasta dar con uno libre (comprobación previa, D2). Si dos altas simultáneas
     * de competiciones distintas generan el mismo, lo resuelve ReintentoCodigoEquipo desde fuera.
     */
    private String nuevoCodigoLibre() {
        for (int i = 0; i < INTENTOS_CODIGO; i++) {
            String codigo = generador.nuevo();
            if (!equipos.existsByCodigo(codigo)) {
                return codigo;
            }
        }
        throw new IllegalStateException("No se ha encontrado un código de equipo libre");
    }

    private Equipo buscarEquipo(Long competicionId, Long equipoId) {
        return equipos.findByIdAndCompeticionId(equipoId, competicionId)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.EQUIPO_NO_ENCONTRADO));
    }

    /** RF2: se quitan los espacios de los extremos. */
    private static String validarNombre(EquipoRequest req) {
        String nombre = req == null || req.nombre() == null ? "" : req.nombre().strip();
        if (nombre.isEmpty()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.NOMBRE_EQUIPO_VACIO);
        }
        if (nombre.length() > MAX_NOMBRE) {
            throw new NegocioException(HttpStatus.BAD_REQUEST,
                    CodigoError.NOMBRE_EQUIPO_DEMASIADO_LARGO);
        }
        return nombre;
    }

    /** RF4: una categoría de otra competición, o sin id, se trata como inexistente. */
    private Categoria buscarCategoria(Long competicionId, EquipoRequest req) {
        Long categoriaId = req == null ? null : req.categoriaId();
        if (categoriaId == null) {
            throw new NegocioException(HttpStatus.NOT_FOUND, CodigoError.CATEGORIA_NO_ENCONTRADA);
        }
        return categorias.findByIdAndCompeticionId(categoriaId, competicionId)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.CATEGORIA_NO_ENCONTRADA));
    }

    /** Comprobación previa (RF3); la garantía real es el índice único uk_equipo_competicion_nombre. */
    private void comprobarDuplicado(Long competicionId, String nombre, Long excluirId) {
        if (equipos.existsNombreEnCompeticion(competicionId, nombre, excluirId)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.EQUIPO_DUPLICADO);
        }
    }

    private static boolean individual(Competicion c) {
        return c.getPersonasPorEquipo() == 1;
    }

    private List<ParticipanteOrgDto> participantesDe(Equipo e) {
        return participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(e.getId()).stream()
                .map(InscripcionService::aDto).toList();
    }

    private static ParticipanteOrgDto aDto(Participante p) {
        return new ParticipanteOrgDto(p.getId(), p.getNombre(),
                p.getTallaCamiseta() == null ? null : p.getTallaCamiseta().name());
    }

    private static EquipoDto aDto(Equipo e, List<ParticipanteOrgDto> integrantes) {
        return new EquipoDto(e.getId(), e.getNombre(), e.getCategoria().getId(),
                e.getCategoria().getNombre(), e.getCodigo(), integrantes);
    }

    /**
     * RF31: el organizador corrige nombre y talla. No toca el PIN ni la sesión: Marta sigue dentro
     * y, al recargar, ve su nombre nuevo. Orden (RF34): competición -> equipo -> participante ->
     * inscripción abierta -> nombre -> talla -> duplicado.
     */
    @Transactional
    public ParticipanteOrgDto editarParticipante(Long organizacionId, Long competicionId,
                                                 Long equipoId, Long participanteId,
                                                 ParticipanteRequest req) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        Participante p = buscarParticipante(e, participanteId);
        acceso.comprobarInscripcion(c);
        comprobarNoIndividual(c);
        String nombre = DatosParticipante.validarNombre(req == null ? null : req.nombre());
        TallaCamiseta talla = DatosParticipante.validarTalla(req == null ? null : req.tallaCamiseta());
        // el propio participante no cuenta como duplicado de sí mismo; la garantía real es el índice
        if (participantes.existsNombreEnEquipo(e.getId(), nombre, p.getId())) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.NOMBRE_PARTICIPANTE_DUPLICADO);
        }
        p.setNombre(nombre);
        p.setTallaCamiseta(talla);
        ParticipanteOrgDto dto = aDto(participantes.saveAndFlush(p));
        avisar(c, e.getId());
        return dto;
    }

    /**
     * RF22: la baja libera la plaza y su sesión deja de valer (ya no existe su resumen). Sus
     * resultados se borran con él, antes (spec 005, RF35).
     */
    @Transactional
    public void eliminarParticipante(Long organizacionId, Long competicionId, Long equipoId,
                                     Long participanteId) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        Participante p = buscarParticipante(e, participanteId);
        acceso.comprobarInscripcion(c);
        comprobarNoIndividual(c);
        resultados.borrarDeParticipante(p.getId());
        participantes.delete(p);
        participantes.flush();
        avisar(c, e.getId());
    }

    /**
     * RF35, D6: cuántos resultados se borrarían al eliminar este equipo. Lo pide el cliente justo
     * antes de mostrar la confirmación, para que la cifra sea la de ese momento. Mismas
     * comprobaciones que eliminarEquipo salvo INSCRIPCION_CERRADA (solo lee).
     */
    @Transactional(readOnly = true)
    public RecuentoResultadosDto recuentoEquipo(Long organizacionId, Long competicionId, Long equipoId) {
        acceso.cargarParaLeer(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        return new RecuentoResultadosDto(resultados.contarDeEquipo(e.getId()));
    }

    /** RF35, D6: igual para una persona; mismas comprobaciones que eliminarParticipante salvo INSCRIPCION_CERRADA. */
    @Transactional(readOnly = true)
    public RecuentoResultadosDto recuentoParticipante(Long organizacionId, Long competicionId, Long equipoId,
                                                      Long participanteId) {
        Competicion c = acceso.cargarParaLeer(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        Participante p = buscarParticipante(e, participanteId);
        comprobarNoIndividual(c);
        return new RecuentoResultadosDto(resultados.countByParticipanteId(p.getId()));
    }

    /**
     * RF40: PIN temporal nuevo. La entidad borra la sesión, los contadores y el bloqueo (también el
     * definitivo). El PIN en claro solo existe en esta respuesta; en la base de datos queda su BCrypt.
     */
    @Transactional
    public PinTemporalDto restablecerPin(Long organizacionId, Long competicionId, Long equipoId,
                                         Long participanteId) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        Equipo e = buscarEquipo(competicionId, equipoId);
        Participante p = buscarParticipante(e, participanteId);
        acceso.comprobarInscripcion(c);
        String pin = generadorPin.temporal();
        p.restablecerPin(encoder.encode(pin));
        participantes.saveAndFlush(p);
        return new PinTemporalDto(pin);
    }

    /** RF8: en individual el participante no se toca suelto; se usa "Editar" o "Eliminar" de la inscripción. */
    private static void comprobarNoIndividual(Competicion c) {
        if (individual(c)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.ACCION_NO_PERMITIDA_INDIVIDUAL);
        }
    }

    /** Un participante de otro equipo o de otra competición es "no encontrado" (misma respuesta). */
    private Participante buscarParticipante(Equipo equipo, Long participanteId) {
        if (participanteId == null) {
            throw new NegocioException(HttpStatus.NOT_FOUND, CodigoError.PARTICIPANTE_NO_ENCONTRADO);
        }
        return participantes.findByIdAndEquipoId(participanteId, equipo.getId())
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.PARTICIPANTE_NO_ENCONTRADO));
    }
}
