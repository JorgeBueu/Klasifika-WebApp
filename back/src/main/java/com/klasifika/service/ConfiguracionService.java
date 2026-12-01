package com.klasifika.service;

import com.klasifika.dto.CompeticionDetalleDto;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.NivelPuntuacion;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.PuntuacionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guardado único de la configuración (spec 003, RF11, RF12, RF20, RF21): nombre, fecha del evento,
 * modalidad, número de bloques y de vías, número de intentos y de zonas (1 a 5) y puntos de esos
 * niveles, todo en una sola operación
 * "todo o nada". Es la única vía para cambiar esos datos; las tres rutas ("Gardar borrador",
 * "Gardar" de "Editar competición" y "Abrir inscricións") llegan aquí con un {@link ModoGuardado}.
 */
@Service
public class ConfiguracionService {

    private static final int MAX_NOMBRE = 100;
    private static final int MAX_PRUEBAS = 50;

    private final AccesoCompeticion acceso;
    private final CompeticionRepository competiciones;
    private final PruebaRepository pruebas;
    private final PuntuacionRepository puntuaciones;
    private final CategoriaRepository categorias;
    private final EquipoRepository equipos;
    private final DetalleCompeticion detalle;
    private final Clock reloj;

    public ConfiguracionService(AccesoCompeticion acceso, CompeticionRepository competiciones,
                                PruebaRepository pruebas, PuntuacionRepository puntuaciones,
                                CategoriaRepository categorias, EquipoRepository equipos,
                                DetalleCompeticion detalle,
                                Clock reloj) {
        this.acceso = acceso;
        this.competiciones = competiciones;
        this.pruebas = pruebas;
        this.puntuaciones = puntuaciones;
        this.categorias = categorias;
        this.equipos = equipos;
        this.detalle = detalle;
        this.reloj = reloj;
    }

    /**
     * Orden fijo (D1): 1) bloquear la fila (404 si no existe o es de otra organización);
     * 2) comprobar el estado; 3) comparar la versión; 4) validar todos los datos a la vez;
     * 5) guardar e incrementar la versión. Como la versión se compara con la fila ya bloqueada,
     * de dos peticiones simultáneas la segunda espera, lee la versión que dejó la primera y falla:
     * el bloqueo pesimista ordena y la versión detecta la vista desactualizada.
     */
    @Transactional
    public CompeticionDetalleDto guardar(Long orgId, Long id, ModoGuardado modo, ConfiguracionRequest req) {
        Competicion c = acceso.cargarParaModificar(orgId, id);
        acceso.comprobarEditable(c);
        if (c.getEstado() != EstadoCompeticion.BORRADOR) {
            if (modo == ModoGuardado.BORRADOR) {
                throw new NegocioException(HttpStatus.CONFLICT, CodigoError.COMPETICION_NO_EN_BORRADOR);
            }
            if (modo == ModoGuardado.ABRIR_INSCRIPCION) {
                throw new NegocioException(HttpStatus.CONFLICT, CodigoError.TRANSICION_NO_PERMITIDA);
            }
        }
        if (req.version() != c.getVersion()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.COMPETICION_MODIFICADA);
        }

        DatosValidos d = validar(orgId, c, modo, req);

        // El saveAndFlush va primero: si el nombre choca con el índice único (otra competición
        // renombrada a la vez), salta antes de tocar pruebas y puntos, y la transacción se deshace.
        c.setNombre(d.nombre());
        c.setFechaEvento(d.fecha());
        c.setPersonasPorEquipo(d.modalidad());
        if (modo == ModoGuardado.ABRIR_INSCRIPCION) {
            c.setEstado(EstadoCompeticion.INSCRIPCION_ABIERTA);
        }
        c.incrementarVersion();
        competiciones.saveAndFlush(c);

        ajustarPruebas(c, TipoPrueba.BLOQUE, d.numBloques());
        ajustarPruebas(c, TipoPrueba.VIA, d.numVias());
        guardarNiveles(c, d.numIntentos(), d.numZonas(), d.puntos());
        pruebas.flush();
        puntuaciones.flush();
        return detalle.de(c);
    }

    /** Datos ya comprobados y normalizados. */
    private record DatosValidos(String nombre, LocalDate fecha, short modalidad, int numBloques,
                                int numVias, int numIntentos, int numZonas,
                                Map<NivelPuntuacion, Integer> puntos) {
    }

    /** Valida todos los datos a la vez (un código por dato) y lanza si alguno falla. */
    private DatosValidos validar(Long orgId, Competicion c, ModoGuardado modo,
                                 ConfiguracionRequest req) {
        ErroresDatos errores = new ErroresDatos();

        String nombre = req.nombre() == null ? "" : req.nombre().strip();
        if (nombre.isEmpty()) {
            errores.anadir(ErroresDatos.NOMBRE, CodigoError.NOMBRE_COMPETICION_VACIO);
        } else if (nombre.length() > MAX_NOMBRE) {
            errores.anadir(ErroresDatos.NOMBRE, CodigoError.NOMBRE_COMPETICION_DEMASIADO_LARGO);
        } else if (competiciones.existsNombreEnOrganizacion(orgId, nombre, c.getId())) {
            errores.anadir(ErroresDatos.NOMBRE, CodigoError.COMPETICION_DUPLICADA);
        }

        LocalDate fecha = leerFecha(req.fechaEvento());
        if (fecha == null) {
            errores.anadir(ErroresDatos.FECHA, CodigoError.FECHA_EVENTO_INVALIDA);
        } else if (fecha.isBefore(CalendarioMadrid.hoy(reloj)) && !fecha.equals(c.getFechaEvento())) {
            // RF8: una fecha guardada que ya pasó se puede conservar, pero no cambiarla por otra pasada
            errores.anadir(ErroresDatos.FECHA, CodigoError.FECHA_EVENTO_PASADA);
        }

        Integer modalidad = req.personasPorEquipo();
        if (modalidad == null || (modalidad != 1 && modalidad != 2)) {
            errores.anadir(ErroresDatos.MODALIDAD, CodigoError.MODALIDAD_INVALIDA);
        } else if (modalidad != c.getPersonasPorEquipo() && equipos.existsByCompeticionId(c.getId())) {
            // RF14: con alguna inscripción (aunque esté vacía) la modalidad no se cambia, en los dos sentidos
            errores.anadir(ErroresDatos.MODALIDAD, CodigoError.MODALIDAD_CON_EQUIPOS);
        }

        validarNumeroPruebas(req.numBloques(), ErroresDatos.BLOQUES, errores);
        validarNumeroPruebas(req.numVias(), ErroresDatos.VIAS, errores);

        Integer numIntentos = validarNumeroNiveles(req.numIntentos(), ErroresDatos.INTENTOS, errores);
        Integer numZonas = validarNumeroNiveles(req.numZonas(), ErroresDatos.ZONAS, errores);

        Map<NivelPuntuacion, Integer> puntos = validarPuntos(req.puntos(), numIntentos, numZonas, errores);

        // RF1: sin categorías no se abren las inscripciones (en borrador y edición sí se guarda, RF2)
        if (modo == ModoGuardado.ABRIR_INSCRIPCION && categorias.countByCompeticionId(c.getId()) == 0) {
            errores.anadirGeneral(CodigoError.SIN_CATEGORIAS);
        }

        errores.lanzarSiHay();
        return new DatosValidos(nombre, fecha, modalidad.shortValue(), req.numBloques(), req.numVias(),
                numIntentos, numZonas, puntos);
    }

    private static LocalDate leerFecha(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static void validarNumeroPruebas(Integer n, String campo, ErroresDatos errores) {
        if (n == null || n < 0) {
            errores.anadir(campo, CodigoError.NUMERO_PRUEBAS_INVALIDO);
        } else if (n > MAX_PRUEBAS) {
            errores.anadir(campo, CodigoError.NUMERO_PRUEBAS_EXCEDE_MAXIMO);
        }
    }

    /** Intentos o zonas: un entero de 1 a 5. Devuelve el número válido o null si falla. */
    private static Integer validarNumeroNiveles(Integer n, String campo, ErroresDatos errores) {
        if (n == null || n < NivelPuntuacion.MIN_NIVELES || n > NivelPuntuacion.MAX_NIVELES) {
            errores.anadir(campo, CodigoError.NUMERO_NIVELES_INVALIDO);
            return null;
        }
        return n;
    }

    /**
     * Puntos de los niveles que existen con {@code numIntentos} intentos y {@code numZonas} zonas
     * (RF18). Solo se miran los tipos con número válido: si ninguno lo es, no se mira "puntos".
     * Mapa ausente o que no es un objeto: PUNTOS_INVALIDOS. Una clave que no es de ningún nivel, o
     * de un intento o zona de posición mayor que el número elegido: NIVEL_PUNTUACION_DESCONOCIDO
     * (antes que PUNTOS_INVALIDOS); las claves de un tipo con número inválido se ignoran. Cada
     * nivel esperado debe venir con un valor >= 0. Devuelve null si algo falla (se lanza después).
     */
    private static Map<NivelPuntuacion, Integer> validarPuntos(Map<String, Integer> recibidos,
                                                              Integer numIntentos, Integer numZonas,
                                                              ErroresDatos errores) {
        if (numIntentos == null && numZonas == null) {
            return null;
        }
        if (recibidos == null) {
            errores.anadir(ErroresDatos.PUNTOS, CodigoError.PUNTOS_INVALIDOS);
            return null;
        }
        for (String clave : recibidos.keySet()) {
            // el tipo se deduce del prefijo, así una clave como BLOQUE_INTENTO_9 se ignora con
            // intentos inválidos igual que BLOQUE_INTENTO_2; "XYZ" no es de ningún tipo
            TipoPrueba tipo = tipoPorPrefijo(clave);
            Integer n = tipo == null ? null : numeroDe(tipo, numIntentos, numZonas);
            if (tipo != null && n == null) {
                continue;
            }
            Optional<NivelPuntuacion> nivel = NivelPuntuacion.desde(clave);
            if (nivel.isEmpty() || !nivel.get().existeCon(n)) {
                errores.anadir(ErroresDatos.PUNTOS, CodigoError.NIVEL_PUNTUACION_DESCONOCIDO);
                return null;
            }
        }
        Map<NivelPuntuacion, Integer> puntos = new EnumMap<>(NivelPuntuacion.class);
        for (TipoPrueba tipo : TipoPrueba.values()) {
            Integer n = numeroDe(tipo, numIntentos, numZonas);
            if (n == null) {
                continue;
            }
            for (NivelPuntuacion nivel : NivelPuntuacion.activos(tipo, n)) {
                Integer valor = recibidos.get(nivel.name());
                if (valor == null || valor < 0) {
                    errores.anadir(ErroresDatos.PUNTOS, CodigoError.PUNTOS_INVALIDOS);
                    return null;
                }
                puntos.put(nivel, valor);
            }
        }
        return puntos;
    }

    private static TipoPrueba tipoPorPrefijo(String clave) {
        if (clave.startsWith("BLOQUE_INTENTO_")) {
            return TipoPrueba.BLOQUE;
        }
        if (clave.startsWith("VIA_ZONA_") || clave.equals(NivelPuntuacion.VIA_SIN_ZONA.name())) {
            return TipoPrueba.VIA;
        }
        return null;
    }

    private static Integer numeroDe(TipoPrueba tipo, Integer numIntentos, Integer numZonas) {
        return tipo == TipoPrueba.BLOQUE ? numIntentos : numZonas;
    }

    /**
     * Las pruebas de un tipo son siempre 1..actual. Al bajar a N se borran las de número mayor
     * que N (de 10 a 8 vías caen la 9 y la 10); al subir se crean desde actual + 1 hasta N. Así
     * nunca quedan huecos ni números repetidos, y las pruebas que se conservan no se tocan.
     */
    private void ajustarPruebas(Competicion c, TipoPrueba tipo, int n) {
        int actual = (int) pruebas.countByCompeticionIdAndTipo(c.getId(), tipo);
        if (n < actual) {
            pruebas.deleteByCompeticionIdAndTipoAndNumeroGreaterThan(c.getId(), tipo, n);
        } else {
            for (int numero = actual + 1; numero <= n; numero++) {
                pruebas.save(new Prueba(c, tipo, numero));
            }
        }
    }

    /**
     * Deja las filas de PUNTUACION exactamente como los niveles pedidos (RF18). La clave es la
     * identidad: las filas cuyo nivel sigue existiendo conservan su id (se actualizan puntos y
     * orden, p. ej. "Sen zona" pasa de orden 4 a 6 al subir de 3 a 5 zonas), las que ya no existen
     * se borran y las que faltan se crean. Los borrados se envían antes que las altas para no
     * chocar con uk_puntuacion_competicion_etiqueta.
     */
    private void guardarNiveles(Competicion c, int numIntentos, int numZonas,
                                Map<NivelPuntuacion, Integer> puntos) {
        List<Puntuacion> filas = puntuaciones.findByCompeticionIdOrderByTipoPruebaAscOrdenAsc(c.getId());
        Map<NivelPuntuacion, Puntuacion> existentes = new EnumMap<>(NivelPuntuacion.class);
        for (Puntuacion fila : filas) {
            Optional<NivelPuntuacion> nivel = fila.getNivel();
            if (nivel.isPresent() && puntos.containsKey(nivel.get())) {
                existentes.put(nivel.get(), fila);
            } else {
                puntuaciones.delete(fila);
            }
        }
        puntuaciones.flush();
        for (Map.Entry<NivelPuntuacion, Integer> e : puntos.entrySet()) {
            NivelPuntuacion nivel = e.getKey();
            int n = nivel.getTipo() == TipoPrueba.BLOQUE ? numIntentos : numZonas;
            Puntuacion fila = existentes.get(nivel);
            if (fila != null) {
                fila.setPuntos(e.getValue());
                fila.setOrden(nivel.orden(n));
            } else {
                puntuaciones.save(new Puntuacion(c, nivel, e.getValue(), nivel.orden(n)));
            }
        }
        puntuaciones.flush();
    }
}
