package com.klasifika.service;

import com.klasifika.dto.ViaMonitorDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.UsuarioRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Asignación de vías a monitores (spec 005, RF5 a RF7). Se guarda al momento, vía a vía, sin pasar
 * por el guardado con versión de la configuración (RF5), y vale en EN_CURSO (RF6).
 */
@Service
public class AsignacionService {

    private final AccesoCompeticion acceso;
    private final PruebaRepository pruebas;
    private final UsuarioRepository usuarios;

    public AsignacionService(AccesoCompeticion acceso, PruebaRepository pruebas, UsuarioRepository usuarios) {
        this.acceso = acceso;
        this.pruebas = pruebas;
        this.usuarios = usuarios;
    }

    /** Las vías de la competición con su monitor, en cualquier estado. */
    @Transactional(readOnly = true)
    public List<ViaMonitorDto> listar(Long organizacionId, Long competicionId) {
        acceso.cargarParaLeer(organizacionId, competicionId);
        return vias(competicionId);
    }

    /**
     * Orden de bloqueos de D2: primero la fila del monitor y después la de COMPETICION. Si el
     * monitor no existe se anota y se responde MONITOR_NO_ENCONTRADO cuando le toca en el orden de
     * errores de RF33 (competición, prueba, FINALIZADA, bloque y, por último, el monitor).
     */
    @Transactional
    public List<ViaMonitorDto> asignar(Long organizacionId, Long competicionId, Long pruebaId, Long monitorId) {
        Optional<Usuario> monitor = monitorId == null ? Optional.empty()
                : usuarios.findParaModificar(monitorId, organizacionId);

        Competicion competicion = acceso.cargarParaModificar(organizacionId, competicionId);
        Prueba prueba = pruebas.findByIdAndCompeticionId(pruebaId, competicionId)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, CodigoError.PRUEBA_NO_ENCONTRADA));
        // RF6: en FINALIZADA no se asigna (ni se quita); en EN_CURSO sí, como excepción al bloqueo
        if (competicion.getEstado() == EstadoCompeticion.FINALIZADA) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.CONFIGURACION_BLOQUEADA);
        }
        if (prueba.getTipo() != TipoPrueba.VIA) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PRUEBA_NO_ES_VIA);
        }
        if (monitorId != null && monitor.isEmpty()) {
            throw new NegocioException(HttpStatus.NOT_FOUND, CodigoError.MONITOR_NO_ENCONTRADO);
        }
        prueba.setMonitor(monitor.orElse(null));
        pruebas.flush();
        return vias(competicionId);
    }

    private List<ViaMonitorDto> vias(Long competicionId) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(competicionId, TipoPrueba.VIA).stream()
                .map(p -> new ViaMonitorDto(p.getId(), p.getNumero(),
                        p.getMonitor() == null ? null : p.getMonitor().getId(),
                        p.getMonitor() == null ? null : p.getMonitor().getNombreCompleto()))
                .toList();
    }
}
