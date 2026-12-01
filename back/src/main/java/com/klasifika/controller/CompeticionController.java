package com.klasifika.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.CompeticionDetalleDto;
import com.klasifika.dto.CompeticionResumenDto;
import com.klasifika.dto.CrearCompeticionRequest;
import com.klasifika.dto.VisibilidadDto;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.ConfiguracionService;
import com.klasifika.service.ModoGuardado;
import com.klasifika.service.VisibilidadClasificacionService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/competiciones")
public class CompeticionController {

    private final CompeticionService competiciones;
    private final ConfiguracionService configuracion;
    private final VisibilidadClasificacionService visibilidad;

    public CompeticionController(CompeticionService competiciones, ConfiguracionService configuracion,
                                 VisibilidadClasificacionService visibilidad) {
        this.competiciones = competiciones;
        this.configuracion = configuracion;
        this.visibilidad = visibilidad;
    }

    @GetMapping
    public List<CompeticionResumenDto> listar(@AuthenticationPrincipal Jwt jwt) {
        return competiciones.listar(UsuarioToken.organizacionId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompeticionDetalleDto crear(@AuthenticationPrincipal Jwt jwt,
                                       @RequestBody CrearCompeticionRequest req) {
        return competiciones.crear(UsuarioToken.organizacionId(jwt), req);
    }

    @GetMapping("/{id}")
    public CompeticionDetalleDto obtener(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return competiciones.obtener(UsuarioToken.organizacionId(jwt), id);
    }

    // Los tres guardados reciben el mismo cuerpo, leído a mano (LectorConfiguracion, D3), y llegan
    // al mismo servicio con un modo distinto: así las reglas están en un solo sitio (D2, RF21).

    /** "Gardar borrador": solo vale con la competición en BORRADOR. */
    @PutMapping("/{id}/borrador")
    public CompeticionDetalleDto gardarBorrador(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                @RequestBody JsonNode cuerpo) {
        return configuracion.guardar(UsuarioToken.organizacionId(jwt), id, ModoGuardado.BORRADOR,
                LectorConfiguracion.leer(cuerpo));
    }

    /** "Gardar" de "Editar competición": vale en BORRADOR e INSCRIPCION_ABIERTA. */
    @PutMapping("/{id}/configuracion")
    public CompeticionDetalleDto gardarEdicion(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                               @RequestBody JsonNode cuerpo) {
        return configuracion.guardar(UsuarioToken.organizacionId(jwt), id, ModoGuardado.EDICION,
                LectorConfiguracion.leer(cuerpo));
    }

    /** "Abrir inscricións": guarda todo y pasa a INSCRIPCION_ABIERTA en una sola operación. */
    @PostMapping("/{id}/abrir-inscripcion")
    public CompeticionDetalleDto abrirInscripcion(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                  @RequestBody JsonNode cuerpo) {
        return configuracion.guardar(UsuarioToken.organizacionId(jwt), id, ModoGuardado.ABRIR_INSCRIPCION,
                LectorConfiguracion.leer(cuerpo));
    }

    /** Cuerpo leído a mano (LectorCambioEstado, spec 010): FINALIZADA exige la casilla como booleano. */
    @PostMapping("/{id}/estado")
    public CompeticionDetalleDto cambiarEstado(@AuthenticationPrincipal Jwt jwt,
                                               @PathVariable Long id,
                                               @RequestBody JsonNode cuerpo) {
        return competiciones.cambiarEstado(UsuarioToken.organizacionId(jwt), id, LectorCambioEstado.leer(cuerpo));
    }

    /**
     * Spec 010, RF22: el interruptor "Mostrar clasificación". El cuerpo se lee a mano y se valida
     * antes de tocar la base de datos: PETICION_INVALIDA va justo después de NO_AUTORIZADO (D64).
     */
    @PutMapping("/{id}/visibilidad-clasificacion")
    public VisibilidadDto visibilidad(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                      @RequestBody(required = false) JsonNode cuerpo) {
        JsonNode valor = cuerpo == null || !cuerpo.isObject() ? null : cuerpo.get("oculta");
        if (valor == null || !valor.isBoolean()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PETICION_INVALIDA);
        }
        return visibilidad.cambiar(UsuarioToken.organizacionId(jwt), id, valor.booleanValue());
    }

    /** Spec 010, RF22: "Publicar clasificación" (sin cuerpo; solo en FINALIZADA). */
    @PostMapping("/{id}/publicar-clasificacion")
    public VisibilidadDto publicar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return visibilidad.publicar(UsuarioToken.organizacionId(jwt), id);
    }

    /** RF1: elimina la competición y todo lo suyo. Sin cuerpo ni versión (RF4). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        competiciones.eliminar(UsuarioToken.organizacionId(jwt), id);
    }
}
