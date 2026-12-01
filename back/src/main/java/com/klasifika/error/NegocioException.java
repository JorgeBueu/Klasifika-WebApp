package com.klasifika.error;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Error de negocio: lleva el estado HTTP y uno o varios códigos para el cliente. */
public class NegocioException extends RuntimeException {

    private final HttpStatus estado;
    private final List<String> codigos;
    private final Instant reintentarDesde;
    private final Map<String, String> campos;

    public NegocioException(HttpStatus estado, String codigo) {
        this(estado, List.of(codigo));
    }

    public NegocioException(HttpStatus estado, List<String> codigos) {
        this(estado, codigos, null);
    }

    /**
     * Errores de los datos del guardado de la configuración (spec 003, RF11): además de los
     * códigos, dice a qué dato corresponde cada uno (campo -> código), para que el cliente pinte
     * cada mensaje junto a su campo.
     */
    public NegocioException(HttpStatus estado, List<String> codigos, Map<String, String> campos) {
        super(String.join(",", codigos));
        this.estado = estado;
        this.codigos = codigos;
        this.reintentarDesde = null;
        this.campos = campos;
    }

    /** Error que dice a partir de cuándo se puede volver a intentar (D11). */
    public NegocioException(HttpStatus estado, String codigo, Instant reintentarDesde) {
        super(codigo);
        this.estado = estado;
        this.codigos = List.of(codigo);
        this.reintentarDesde = reintentarDesde;
        this.campos = null;
    }

    public HttpStatus getEstado() { return estado; }
    public List<String> getCodigos() { return codigos; }
    public Instant getReintentarDesde() { return reintentarDesde; }
    public Map<String, String> getCampos() { return campos; }
}
