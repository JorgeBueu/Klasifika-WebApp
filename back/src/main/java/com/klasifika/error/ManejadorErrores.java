package com.klasifika.error;

import com.fasterxml.jackson.databind.JsonMappingException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Convierte las excepciones en respuestas {"codigos": [...]}; el cliente nunca recibe un 500 por entrada mala. */
@RestControllerAdvice
public class ManejadorErrores {

    private final Clock reloj;

    /** Spring usa este: el reloj de RelojConfig (adelantable en los tests). */
    @Autowired
    public ManejadorErrores(Clock reloj) {
        this.reloj = reloj;
    }

    /** Para los tests de la 001 que crean el manejador a mano y no miran el reloj. */
    public ManejadorErrores() {
        this(Clock.systemUTC());
    }

    @ExceptionHandler(NegocioException.class)
    public ResponseEntity<ErrorRespuesta> negocio(NegocioException e) {
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.status(e.getEstado());
        // 429: la cabecera estándar Retry-After lleva los segundos que faltan (D11)
        if (e.getEstado() == HttpStatus.TOO_MANY_REQUESTS && e.getReintentarDesde() != null) {
            // el reloj inyectado (no Instant.now()) para que los tests con reloj simulado cuadren;
            // se redondea hacia arriba: nunca se promete un reintento antes de tiempo
            long milis = Duration.between(reloj.instant(), e.getReintentarDesde()).toMillis();
            long segundos = Math.max(1, (milis + 999) / 1000);
            respuesta.header(HttpHeaders.RETRY_AFTER, Long.toString(segundos));
        }
        return respuesta.body(new ErrorRespuesta(e.getCodigos(), e.getReintentarDesde(), e.getCampos()));
    }

    /**
     * Cuerpo ilegible. Si Jackson sabe en qué campo falló (fecha imposible como "2027-06-31",
     * un texto donde va un número...), se devuelve el código de ese campo; si el JSON ni
     * siquiera es JSON, PETICION_INVALIDA.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorRespuesta> cuerpoIlegible(HttpMessageNotReadableException e) {
        String codigo = CodigoError.PETICION_INVALIDA;
        HttpStatus estado = HttpStatus.BAD_REQUEST;
        if (e.getCause() instanceof JsonMappingException jme && !jme.getPath().isEmpty()) {
            String campo = jme.getPath().get(0).getFieldName();
            if (campo != null) {
                switch (campo) {
                    case "fechaEvento" -> codigo = CodigoError.FECHA_EVENTO_INVALIDA;
                    case "personasPorEquipo" -> codigo = CodigoError.MODALIDAD_INVALIDA;
                    case "numBloques", "numVias" -> codigo = CodigoError.NUMERO_PRUEBAS_INVALIDO;
                    case "puntos" -> codigo = CodigoError.PUNTOS_INVALIDOS;
                    // un id de categoría que no es un número es una categoría que no existe
                    case "categoriaId" -> {
                        codigo = CodigoError.CATEGORIA_NO_ENCONTRADA;
                        estado = HttpStatus.NOT_FOUND;
                    }
                    case "participanteId" -> {
                        codigo = CodigoError.PARTICIPANTE_NO_ENCONTRADO;
                        estado = HttpStatus.NOT_FOUND;
                    }
                    default -> { }
                }
            }
        }
        return respuesta(estado, List.of(codigo));
    }

    /**
     * Violación de una restricción de la base de datos: la garantía final contra duplicados
     * cuando dos peticiones llegan a la vez y las dos pasan la comprobación previa del servicio.
     * Se identifica por el nombre de la restricción, no por el texto del mensaje.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorRespuesta> integridad(DataIntegrityViolationException e) {
        String restriccion = Restricciones.nombre(e);
        HttpStatus estado = HttpStatus.CONFLICT;
        String codigo = CodigoError.PETICION_INVALIDA;
        Map<String, String> campos = null;
        if (restriccion != null) {
            switch (restriccion.toLowerCase()) {
                case "uk_categoria_competicion_nombre" -> codigo = CodigoError.CATEGORIA_DUPLICADA;
                case "uk_competicion_organizacion_nombre" -> {
                    // dos competiciones renombradas a la vez al mismo nombre (RF11): sale sola, con su campo
                    codigo = CodigoError.COMPETICION_DUPLICADA;
                    campos = Map.of("nombre", CodigoError.COMPETICION_DUPLICADA);
                }
                case "uk_equipo_competicion_nombre" -> codigo = CodigoError.EQUIPO_DUPLICADO;
                case "uk_participante_equipo_nombre" -> codigo = CodigoError.NOMBRE_PARTICIPANTE_DUPLICADO;
                case "ck_participante_talla" -> {
                    estado = HttpStatus.BAD_REQUEST;
                    codigo = CodigoError.TALLA_INVALIDA;
                }
                // red de seguridad del borrado de categorías con equipos (RF24)
                case "fk_equipo_categoria" -> codigo = CodigoError.CATEGORIA_CON_EQUIPOS;
                // dos altas de monitor simultáneas con el mismo usuario, sin distinguir mayúsculas (RF2)
                case "uk_usuario_nombre_usuario" -> codigo = CodigoError.USUARIO_DUPLICADO;
                // red de seguridad de la eliminación de un monitor que es autor de resultados (RF4)
                case "fk_resultado_usuario" -> codigo = CodigoError.MONITOR_CON_RESULTADOS;
                default -> { }
            }
        }
        return ResponseEntity.status(estado).body(new ErrorRespuesta(List.of(codigo), null, campos));
    }

    /** Un id que no es un número (/api/competiciones/abc) es un recurso que no existe: 404. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorRespuesta> idConTipoIncorrecto(MethodArgumentTypeMismatchException e) {
        String codigo = switch (e.getName()) {
            case "categoriaId" -> CodigoError.CATEGORIA_NO_ENCONTRADA;
            case "equipoId" -> CodigoError.EQUIPO_NO_ENCONTRADO;
            case "participanteId" -> CodigoError.PARTICIPANTE_NO_ENCONTRADO;
            case "pruebaId" -> CodigoError.PRUEBA_NO_ENCONTRADA;
            case "monitorId" -> CodigoError.MONITOR_NO_ENCONTRADO;
            default -> CodigoError.COMPETICION_NO_ENCONTRADA;
        };
        return respuesta(HttpStatus.NOT_FOUND, List.of(codigo));
    }

    private static ResponseEntity<ErrorRespuesta> respuesta(HttpStatus estado, List<String> codigos) {
        return ResponseEntity.status(estado).body(new ErrorRespuesta(codigos));
    }
}
