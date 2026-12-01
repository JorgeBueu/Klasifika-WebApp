package com.klasifika.service;

import com.klasifika.directo.CanalDirecto;
import com.klasifika.dto.ClasificacionDto;
import com.klasifika.dto.EquipoBuscadoDto;
import com.klasifika.dto.FichaEquipoDto;
import com.klasifika.dto.RegistroPruebaDto;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Prueba;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Lo que hace el organizador desde "Resultados" (spec 005, RF31, RF32; spec 009): buscar, ver la
 * clasificación y la ficha de un equipo (estas dos también en FINALIZADA) y registrar, corregir o
 * borrar cualquier resultado, de bloques y de vías, con o sin monitor. Orden de errores (RF33):
 * COMPETICION_NO_ENCONTRADA -> RESULTADOS_CERRADOS -> PRUEBA_NO_ENCONTRADA ->
 * PARTICIPANTE_NO_ENCONTRADO -> NIVEL_NO_VALIDO o RESULTADO_NO_ENCONTRADO. Las escrituras toman el
 * bloqueo de la competición (D3).
 */
@Service
public class ResultadosOrganizadorService {

    private final AccesoCompeticion acceso;
    private final RegistroResultados registro;
    private final ConsultaResultados consulta;
    private final CalculoClasificacion calculo;
    private final CanalDirecto canal;

    public ResultadosOrganizadorService(AccesoCompeticion acceso, RegistroResultados registro,
                                        ConsultaResultados consulta, CalculoClasificacion calculo,
                                        CanalDirecto canal) {
        this.acceso = acceso;
        this.registro = registro;
        this.consulta = consulta;
        this.calculo = calculo;
        this.canal = canal;
    }

    @Transactional(readOnly = true)
    public List<EquipoBuscadoDto> buscar(Long organizacionId, Long competicionId, String texto) {
        Competicion c = enCursoParaLeer(organizacionId, competicionId);
        return consulta.buscar(c.getId(), texto);
    }

    /**
     * Clasificación de todas las categorías (spec 009, RF1 a RF5). REPEATABLE_READ: todas las
     * consultas ven la base de datos del mismo instante, así que un registro simultáneo se ve entero
     * o no se ve (RF4, D35).
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ClasificacionDto clasificacion(Long organizacionId, Long competicionId) {
        Competicion c = paraClasificacion(organizacionId, competicionId);
        return new ClasificacionDto(c.getEstado().name(), calculo.calcular(c));
    }

    /**
     * Ficha de un equipo (RF10): calcula la clasificación en la misma transacción y toma de ella la
     * posición, el empate y los puntos del equipo, para que ficha y tabla cuadren (D35).
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public FichaEquipoDto ficha(Long organizacionId, Long competicionId, Long equipoId) {
        Competicion c = paraClasificacion(organizacionId, competicionId);
        return consulta.ficha(c, equipoId, calculo.calcular(c));
    }

    /**
     * Abre el canal en directo (spec 009, RF15, D26, D31). La competición tiene que ser de la
     * organización del token (si no, COMPETICION_NO_ENCONTRADA) y estar EN_CURSO (si no,
     * RESULTADOS_CERRADOS). Se toma el bloqueo de la fila (FOR UPDATE), el mismo que "Finalizar": una
     * suscripción y un "Finalizar" simultáneos van uno detrás de otro, así que nunca queda un canal
     * abierto en una competición ya finalizada.
     *
     * @param expira cuándo caduca el token del organizador; el canal se cierra entonces (null = ya)
     */
    @Transactional
    public SseEmitter abrirDirecto(Long organizacionId, Long competicionId, Instant expira) {
        Competicion c = enCursoParaModificar(organizacionId, competicionId);
        Duration vida = expira == null ? Duration.ZERO : Duration.between(Instant.now(), expira);
        return canal.abrir(c.getId(), vida);
    }

    /** La pantalla de edición de una prueba (vía o bloque) para un equipo. */
    @Transactional(readOnly = true)
    public RegistroPruebaDto prueba(Long organizacionId, Long competicionId, Long pruebaId, Long equipoId) {
        Competicion c = enCursoParaLeer(organizacionId, competicionId);
        Prueba prueba = registro.prueba(c, pruebaId);
        return consulta.registroPrueba(c, prueba, equipoId);
    }

    /** RF31: registra o corrige, todo o nada, con el usuario del organizador como autor. */
    @Transactional
    public void registrar(Long organizacionId, Long usuarioId, Long competicionId, Long pruebaId,
                          ResultadosRequest req) {
        Competicion c = enCursoParaModificar(organizacionId, competicionId);
        Prueba prueba = registro.prueba(c, pruebaId);
        registro.registrarLote(c, prueba, req, usuarioId);
    }

    /** RF31: borra el resultado de cualquier participante en cualquier prueba. */
    @Transactional
    public void borrar(Long organizacionId, Long competicionId, Long pruebaId, Long participanteId) {
        Competicion c = enCursoParaModificar(organizacionId, competicionId);
        Prueba prueba = registro.prueba(c, pruebaId);
        registro.borrarDe(c, prueba, participanteId);
    }

    /** Spec 009, RF5 (T-4): se lee en EN_CURSO y FINALIZADA; en los demás estados, RESULTADOS_CERRADOS. */
    private Competicion paraClasificacion(Long organizacionId, Long competicionId) {
        Competicion c = acceso.cargarParaLeer(organizacionId, competicionId);
        if (c.getEstado() != EstadoCompeticion.EN_CURSO && c.getEstado() != EstadoCompeticion.FINALIZADA) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.RESULTADOS_CERRADOS);
        }
        return c;
    }

    private Competicion enCursoParaLeer(Long organizacionId, Long competicionId) {
        Competicion c = acceso.cargarParaLeer(organizacionId, competicionId);
        registro.comprobarEnCurso(c);
        return c;
    }

    private Competicion enCursoParaModificar(Long organizacionId, Long competicionId) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);
        registro.comprobarEnCurso(c);
        return c;
    }
}
