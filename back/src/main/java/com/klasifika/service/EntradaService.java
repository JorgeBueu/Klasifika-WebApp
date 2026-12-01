package com.klasifika.service;

import com.klasifika.dto.CodigoRequest;
import com.klasifika.dto.EntradaDto;
import com.klasifika.dto.EquipoPublicoDto;
import com.klasifika.dto.PinNovoRequest;
import com.klasifika.dto.XaEstouRequest;
import com.klasifika.dto.UnirseRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoPin;
import com.klasifika.entity.Participante;
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.IdsEquipo;
import com.klasifika.repository.ParticipanteRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entrada pública con el código de equipo (spec 002). Orden de comprobaciones (RF34):
 * límite de códigos (429) -> código (404) -> entrada abierta (409) -> equipo completo (409) ->
 * nombre -> talla -> PIN -> nombre duplicado (409). En "Unirme ao equipo" se bloquea la fila de
 * la competición (D5), igual que el cambio de estado, así que dos altas en la última plaza se
 * ejecutan de una en una.
 */
@Service
public class EntradaService {

    private final AccesoCompeticion acceso;
    private final EquipoRepository equipos;
    private final ParticipanteRepository participantes;
    private final LimiteIntentosCodigo limite;
    private final TokenSesion tokens;
    private final PasswordEncoder encoder;
    private final Clock reloj;
    private final ApplicationEventPublisher eventos;

    public EntradaService(AccesoCompeticion acceso, EquipoRepository equipos,
                          ParticipanteRepository participantes, LimiteIntentosCodigo limite,
                          TokenSesion tokens, PasswordEncoder encoder, Clock reloj,
                          ApplicationEventPublisher eventos) {
        this.acceso = acceso;
        this.equipos = equipos;
        this.participantes = participantes;
        this.limite = limite;
        this.tokens = tokens;
        this.encoder = encoder;
        this.reloj = reloj;
        this.eventos = eventos;
    }

    /** Código normalizado y los ids de su equipo y de su competición. */
    private record Localizado(String codigo, IdsEquipo ids) {
    }

    /**
     * RF13 y RF39: ¿el origen puede preguntar? ¿el código corresponde a un equipo? Todo código
     * que no vale (inexistente, eliminado, sustituido o mal formado) da la misma respuesta y
     * cuenta como fallo del origen. Solo se leen ids: la competición se carga después, ya
     * bloqueada (D6).
     */
    private Localizado localizar(String codigoCrudo, String origen) {
        limite.comprobar(origen);
        String codigo = CodigoEquipo.normalizar(codigoCrudo).orElseThrow(() -> codigoNoValido(origen));
        IdsEquipo ids = equipos.buscarIds(codigo).orElseThrow(() -> codigoNoValido(origen));
        return new Localizado(codigo, ids);
    }

    /** Registra el fallo del origen y devuelve la excepción (siempre la misma, RF13). */
    private NegocioException codigoNoValido(String origen) {
        limite.registrarFallo(origen);
        return new NegocioException(HttpStatus.NOT_FOUND, CodigoError.CODIGO_NO_VALIDO);
    }

    /**
     * Bloquea la competición y recién entonces carga el equipo por su código (D6): si mientras se
     * esperaba el organizador cambió el código o eliminó el equipo, ya no aparece (CODIGO_NO_VALIDO).
     */
    private Equipo cargarBloqueado(Localizado loc, String origen, boolean admiteSoloLectura) {
        acceso.bloquear(loc.ids().competicionId()).orElseThrow(() -> codigoNoValido(origen));
        Equipo e = equipos.buscarPorCodigo(loc.codigo()).orElseThrow(() -> codigoNoValido(origen));
        if (!e.getId().equals(loc.ids().equipoId())) {
            throw codigoNoValido(origen);   // el código ahora es de otro equipo (reasignado)
        }
        comprobarEntrada(e, admiteSoloLectura);
        return e;
    }

    /**
     * RF19 y, desde la spec 010 (RF18, P4): con la competición en FINALIZADA un código válido solo da
     * paso mientras dure el periodo de solo lectura y solo a las operaciones que lo admiten (consulta,
     * "Xa estou no equipo" y el PIN nuevo). "Unirme ao equipo" ("Entrar" en individual) no lo admite.
     * Pasado el plazo, o con fecha_fin vacía, todo da ENTRADA_CERRADA.
     */
    private void comprobarEntrada(Equipo e, boolean admiteSoloLectura) {
        Competicion c = e.getCompeticion();
        boolean abierta = c.getEstado().inscripcionAbierta()
                || (admiteSoloLectura && PlazoLectura.vigente(c.getEstado(), c.getFechaFin(), reloj.instant()));
        if (!abierta) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.ENTRADA_CERRADA);
        }
    }

    /** RF14: datos del equipo para quien escribe un código válido. No cambia nada en el servidor. */
    @Transactional(readOnly = true)
    public EquipoPublicoDto consultar(CodigoRequest req, String origen) {
        Localizado loc = localizar(req == null ? null : req.codigo(), origen);
        Equipo e = equipos.buscarPorCodigo(loc.codigo()).orElseThrow(() -> codigoNoValido(origen));
        comprobarEntrada(e, true);
        List<Participante> integrantes =
                participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(e.getId());
        return new EquipoPublicoDto(e.getCompeticion().getNombre(),
                e.getCompeticion().getOrganizacion().getNombre(), e.getId(), e.getNombre(),
                e.getCategoria().getNombre(), DatosParticipante.integrantes(integrantes),
                DatosParticipante.plazasLibres(e.getCompeticion(), integrantes.size()),
                e.getCompeticion().getPersonasPorEquipo(), e.getCompeticion().getEstado().name());
    }

    /** RF15 a RF17 y RF20: crea al participante con su PIN y le abre una sesión. */
    @Transactional
    public EntradaDto unirse(UnirseRequest req, String origen) {
        Localizado loc = localizar(req == null ? null : req.codigo(), origen);
        Equipo e = cargarBloqueado(loc, origen, false);

        if (participantes.countByEquipoId(e.getId()) >= e.getCompeticion().getPersonasPorEquipo()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.EQUIPO_COMPLETO);
        }
        // En individual (spec 004, RF10) el nombre es el de la inscripción: lo que llegue se ignora
        boolean individual = e.getCompeticion().getPersonasPorEquipo() == 1;
        String nombre = individual ? e.getNombre() : DatosParticipante.validarNombre(req.nombre());
        TallaCamiseta talla = DatosParticipante.validarTalla(req.tallaCamiseta());
        ReglasPin.validarNuevo(req.pin());
        // Comprobación previa; la garantía real es el índice uk_participante_equipo_nombre
        if (!individual && participantes.existsNombreEnEquipo(e.getId(), nombre, null)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.NOMBRE_PARTICIPANTE_DUPLICADO);
        }

        // BCrypt: solo se guarda el resumen del PIN, nunca el PIN (RF12)
        Participante p = participantes.saveAndFlush(
                new Participante(e, nombre, talla, encoder.encode(req.pin()), reloj.instant()));
        // Spec 009, T-5: entra una persona nueva; la clasificación en directo se actualiza tras el commit
        eventos.publishEvent(CambioCompeticion.cambio(e.getCompeticion(), e.getId()));
        return abrirSesion(p);
    }

    /**
     * RF20: token nuevo; su resumen sustituye al anterior (el otro móvil pierde la sesión).
     * El token en claro solo existe en esta respuesta.
     */
    private EntradaDto abrirSesion(Participante p) {
        TokenSesion.Generado token = tokens.generar();
        p.abrirSesion(token.resumen());
        participantes.saveAndFlush(p);
        List<Participante> delEquipo =
                participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(p.getEquipo().getId());
        return new EntradaDto(false, token.claro(), DatosParticipante.bienvenida(p, delEquipo));
    }

    /**
     * RF36 a RF38 (paso 1). Orden (RF34): límite de códigos -> código -> entrada abierta ->
     * participante -> bloqueo definitivo -> bloqueo temporal -> PIN. Con el PIN vigente correcto:
     * sesión nueva (RF36) o, si es un PIN temporal, "debe elegir PIN" sin sesión (RF38).
     *
     * <p>{@code noRollbackFor}: un PIN incorrecto termina en una excepción (401/423), pero el
     * contador de fallos tiene que quedar guardado igualmente (D5). Por eso aquí no se escribe
     * nada antes de {@link #comprobarPin}: si algo se escribiera y después fallase, se guardaría.
     */
    @Transactional(noRollbackFor = NegocioException.class)
    public EntradaDto xaEstou(XaEstouRequest req, String origen) {
        Localizado loc = localizar(req == null ? null : req.codigo(), origen);
        Equipo e = cargarBloqueado(loc, origen, true);
        Participante p = comprobarPin(e, req.participanteId(), req.pin());
        if (p.isPinTemporal()) {
            return new EntradaDto(true, null, null);
        }
        return abrirSesion(p);
    }

    /**
     * RF38 (paso 2): vuelve a comprobar el participante y el PIN temporal con las mismas reglas
     * y contadores que el paso 1; después valida y guarda el PIN nuevo y abre la sesión. El acierto
     * del temporal queda guardado aunque el PIN nuevo se rechace.
     */
    @Transactional(noRollbackFor = NegocioException.class)
    public EntradaDto elegirPinNovo(PinNovoRequest req, String origen) {
        Localizado loc = localizar(req == null ? null : req.codigo(), origen);
        Equipo e = cargarBloqueado(loc, origen, true);
        Participante p = comprobarPin(e, req.participanteId(), req.pinActual());
        if (!p.isPinTemporal()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.CAMBIO_PIN_NO_PERMITIDO);
        }
        ReglasPin.validarNuevo(req.pinNovo());
        if (req.pinNovo().equals(req.pinActual())) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PIN_IGUAL_AL_TEMPORAL);
        }
        p.fijarPinPropio(encoder.encode(req.pinNovo()));
        return abrirSesion(p);
    }

    /**
     * RF36 y RF37: busca al participante en el equipo del código (inexistente, eliminado o de
     * otro equipo dan la misma respuesta) y comprueba su PIN. Los bloqueos se miran antes que el
     * PIN y durante ellos el PIN ni se comprueba ni cuenta. Un PIN mal formado cuenta como fallo.
     * Un acierto pone a cero los dos contadores. Los cambios se guardan en el momento, porque
     * justo después puede lanzarse una excepción (ver {@code noRollbackFor}).
     */
    private Participante comprobarPin(Equipo e, Long participanteId, String pin) {
        Participante p = (participanteId == null ? Optional.<Participante>empty()
                : participantes.findByIdAndEquipoId(participanteId, e.getId()))
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.PARTICIPANTE_NO_ENCONTRADO));
        // a microsegundos: es lo que guarda PostgreSQL, así la hora que se devuelve es la que se lee después
        Instant ahora = reloj.instant().truncatedTo(ChronoUnit.MICROS);

        switch (p.estadoPin(ahora)) {
            case DEFINITIVO -> throw new NegocioException(HttpStatus.LOCKED,
                    CodigoError.PIN_BLOQUEADO_DEFINITIVO);
            case BLOQUEADO -> throw new NegocioException(HttpStatus.LOCKED,
                    CodigoError.PIN_BLOQUEADO, p.finBloqueo());
            case LIBRE -> { }
        }
        // hash_pin vacío solo tras el borrado de datos (spec 012, B3): se trata como PIN incorrecto
        if (!ReglasPin.bienFormado(pin) || p.getHashPin() == null || !encoder.matches(pin, p.getHashPin())) {
            EstadoPin resultado = p.registrarFallo(ahora);
            participantes.saveAndFlush(p);
            throw switch (resultado) {
                case LIBRE -> new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.PIN_INCORRECTO);
                case BLOQUEADO -> new NegocioException(HttpStatus.LOCKED,
                        CodigoError.PIN_BLOQUEADO, p.finBloqueo());
                case DEFINITIVO -> new NegocioException(HttpStatus.LOCKED,
                        CodigoError.PIN_BLOQUEADO_DEFINITIVO);
            };
        }
        p.registrarAcierto();
        return participantes.saveAndFlush(p);
    }
}
