package com.klasifika.service;

import com.klasifika.dto.CompeticionMonitorDto;
import com.klasifika.dto.CompeticionMonitorDto.ViaDto;
import com.klasifika.dto.EquipoBuscadoDto;
import com.klasifika.dto.RegistroPruebaDto;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.UsuarioRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lo que hace el monitor con sus vías (spec 005, RF24 a RF29). Orden de errores de las operaciones
 * sobre una vía (RF33): COMPETICION_NO_ENCONTRADA -> RESULTADOS_CERRADOS -> PRUEBA_NO_ENCONTRADA ->
 * NO_AUTORIZADO (la prueba es un bloque) -> VIA_NO_ASIGNADA -> PARTICIPANTE_NO_ENCONTRADO ->
 * NIVEL_NO_VALIDO (registro) o RESULTADO_NO_ENCONTRADO (borrado). Las consultas siguen el mismo
 * orden hasta VIA_NO_ASIGNADA.
 *
 * <p>Las escrituras bloquean primero la fila del monitor y después la de COMPETICION (D2), el mismo
 * orden que la asignación y la eliminación de monitores, para que nunca se crucen (RF7). Si el
 * monitor ya no existe (token vigente de un monitor eliminado) no hay error interno: sus vías
 * quedaron sin monitor, así que lo único que puede salir es VIA_NO_ASIGNADA (RF9).
 */
@Service
public class ResultadosMonitorService {

    private final AccesoCompeticion acceso;
    private final PruebaRepository pruebas;
    private final UsuarioRepository usuarios;
    private final RegistroResultados registro;
    private final ConsultaResultados consulta;

    public ResultadosMonitorService(AccesoCompeticion acceso, PruebaRepository pruebas,
                                    UsuarioRepository usuarios, RegistroResultados registro,
                                    ConsultaResultados consulta) {
        this.acceso = acceso;
        this.pruebas = pruebas;
        this.usuarios = usuarios;
        this.registro = registro;
        this.consulta = consulta;
    }

    /** RF24: las competiciones EN_CURSO de la organización donde el monitor tiene vías, con esas vías. */
    @Transactional(readOnly = true)
    public List<CompeticionMonitorDto> competiciones(Long organizacionId, Long monitorId) {
        Map<Long, String> nombres = new LinkedHashMap<>();
        Map<Long, Boolean> individuales = new LinkedHashMap<>();
        Map<Long, List<ViaDto>> vias = new LinkedHashMap<>();
        for (Prueba via : pruebas.viasDeMonitorEnCurso(monitorId, organizacionId)) {
            Competicion c = via.getCompeticion();
            nombres.put(c.getId(), c.getNombre());
            individuales.put(c.getId(), c.getPersonasPorEquipo() == 1);
            vias.computeIfAbsent(c.getId(), k -> new ArrayList<>()).add(new ViaDto(via.getId(), via.getNumero()));
        }
        List<CompeticionMonitorDto> lista = new ArrayList<>();
        nombres.forEach((id, nombre) ->
                lista.add(new CompeticionMonitorDto(id, nombre, individuales.get(id), vias.get(id))));
        return lista;
    }

    /** RF25: buscador de equipos o personas de la competición. */
    @Transactional(readOnly = true)
    public List<EquipoBuscadoDto> buscar(Long organizacionId, Long monitorId, Long competicionId,
                                         Long pruebaId, String texto) {
        Competicion c = acceso.cargarParaLeer(organizacionId, competicionId);
        viaPropia(c, pruebaId, monitorId);
        return consulta.buscar(c.getId(), texto);
    }

    /** RF25: la pantalla de registro de la vía para un equipo, con lo ya registrado. */
    @Transactional(readOnly = true)
    public RegistroPruebaDto prueba(Long organizacionId, Long monitorId, Long competicionId, Long pruebaId,
                                    Long equipoId) {
        Competicion c = acceso.cargarParaLeer(organizacionId, competicionId);
        Prueba via = viaPropia(c, pruebaId, monitorId);
        return consulta.registroPrueba(c, via, equipoId);
    }

    /** RF27: guarda o sustituye el resultado de cada integrante enviado, todo o nada. */
    @Transactional
    public void registrar(Long organizacionId, Long monitorId, Long competicionId, Long pruebaId,
                          ResultadosRequest req) {
        Competicion c = bloquear(organizacionId, monitorId, competicionId);
        Prueba via = viaPropia(c, pruebaId, monitorId);
        registro.registrarLote(c, via, req, monitorId);
    }

    /** RF28: borra el resultado de un integrante en su vía. */
    @Transactional
    public void borrar(Long organizacionId, Long monitorId, Long competicionId, Long pruebaId,
                       Long participanteId) {
        Competicion c = bloquear(organizacionId, monitorId, competicionId);
        Prueba via = viaPropia(c, pruebaId, monitorId);
        registro.borrarDe(c, via, participanteId);
    }

    /**
     * D2: primero la fila del monitor y después la competición. Un monitor inexistente no es un
     * error aquí: simplemente no tendrá ninguna vía asignada y fallará en {@link #viaPropia}.
     */
    private Competicion bloquear(Long organizacionId, Long monitorId, Long competicionId) {
        usuarios.findParaModificar(monitorId, organizacionId);
        return acceso.cargarParaModificar(organizacionId, competicionId);
    }

    /**
     * EN_CURSO -> la prueba existe -> es una vía -> es de este monitor. Se mira el monitor de la
     * vía, que se lee ya con el bloqueo de la competición: si el organizador la cambió justo antes,
     * se ve aquí (RF7).
     */
    private Prueba viaPropia(Competicion c, Long pruebaId, Long monitorId) {
        registro.comprobarEnCurso(c);
        Prueba prueba = registro.prueba(c, pruebaId);
        if (prueba.getTipo() != TipoPrueba.VIA) {
            throw new NegocioException(HttpStatus.FORBIDDEN, CodigoError.NO_AUTORIZADO);
        }
        if (prueba.getMonitor() == null || !prueba.getMonitor().getId().equals(monitorId)) {
            throw new NegocioException(HttpStatus.FORBIDDEN, CodigoError.VIA_NO_ASIGNADA);
        }
        return prueba;
    }
}
