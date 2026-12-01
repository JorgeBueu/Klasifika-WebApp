package com.klasifika.service;

import com.klasifika.dto.BienvenidaDto;
import com.klasifika.dto.IntegranteDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.Participante;
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Validaciones y conversiones de los datos de un participante, comunes a "Unirme ao equipo", a la
 * corrección que hace el propio participante y a la que hace el organizador.
 */
public final class DatosParticipante {

    private static final int MAX_NOMBRE = 50;

    private DatosParticipante() {
    }

    /** RF14: se quitan los espacios de los extremos; no puede quedar vacío ni pasar de 50 caracteres. */
    public static String validarNombre(String crudo) {
        String nombre = crudo == null ? "" : crudo.strip();
        if (nombre.isEmpty()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.NOMBRE_PARTICIPANTE_VACIO);
        }
        if (nombre.length() > MAX_NOMBRE) {
            throw new NegocioException(HttpStatus.BAD_REQUEST,
                    CodigoError.NOMBRE_PARTICIPANTE_DEMASIADO_LARGO);
        }
        return nombre;
    }

    /** RF17: null o "" = sin talla; si no, una de la lista, escrita exactamente ("m" no vale). */
    public static TallaCamiseta validarTalla(String texto) {
        if (texto == null || texto.isEmpty()) {
            return null;
        }
        return TallaCamiseta.desde(texto).orElseThrow(
                () -> new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.TALLA_INVALIDA));
    }

    /** Plazas que quedan en un equipo (nunca negativas, por ejemplo si se baja la modalidad). */
    public static int plazasLibres(Competicion c, long ocupadas) {
        return (int) Math.max(0, c.getPersonasPorEquipo() - ocupadas);
    }

    public static List<IntegranteDto> integrantes(List<Participante> delEquipo) {
        return delEquipo.stream().map(p -> new IntegranteDto(p.getId(), p.getNombre())).toList();
    }

    /** Bienvenida de un participante; delEquipo ya viene en orden de entrada. */
    public static BienvenidaDto bienvenida(Participante p, List<Participante> delEquipo) {
        Equipo e = p.getEquipo();
        Competicion c = e.getCompeticion();
        return new BienvenidaDto(p.getId(), p.getNombre(),
                p.getTallaCamiseta() == null ? null : p.getTallaCamiseta().name(),
                e.getId(), e.getNombre(), e.getCategoria().getNombre(), c.getNombre(),
                c.getOrganizacion().getNombre(), c.getEstado().name(), integrantes(delEquipo),
                plazasLibres(c, delEquipo.size()), c.getEstado().edicionParticipante(),
                c.getPersonasPorEquipo(), c.isClasificacionOculta());
    }
}
