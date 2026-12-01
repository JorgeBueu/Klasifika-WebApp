package com.klasifika.service;

import com.klasifika.dto.CategoriaDto;
import com.klasifika.dto.CategoriaRequest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.EquipoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orden de comprobaciones en todas las operaciones: 1) la competición existe y es mía (404),
 * 2) la configuración sigue editable (409), 3) la entrada es válida (400), 4) no hay duplicado (409).
 */
@Service
public class CategoriaService {

    private static final int MAX_NOMBRE = 50;

    private final AccesoCompeticion acceso;
    private final CategoriaRepository categorias;
    private final EquipoRepository equipos;

    public CategoriaService(AccesoCompeticion acceso, CategoriaRepository categorias,
                            EquipoRepository equipos) {
        this.acceso = acceso;
        this.categorias = categorias;
        this.equipos = equipos;
    }

    @Transactional
    public CategoriaDto crear(Long organizacionId, Long competicionId, CategoriaRequest req) {
        Competicion competicion = cargarEditable(organizacionId, competicionId);
        String nombre = validarNombre(req);
        comprobarDuplicado(competicionId, nombre, null);
        // saveAndFlush manda el INSERT ya, para que un choque con el índice único salte aquí
        // y no al final de la transacción
        return aDto(categorias.saveAndFlush(new Categoria(competicion, nombre)));
    }

    @Transactional
    public CategoriaDto renombrar(Long organizacionId, Long competicionId, Long categoriaId,
                                  CategoriaRequest req) {
        cargarEditable(organizacionId, competicionId);
        Categoria c = buscar(competicionId, categoriaId);
        String nombre = validarNombre(req);
        comprobarDuplicado(competicionId, nombre, c.getId());
        c.setNombre(nombre);
        return aDto(categorias.saveAndFlush(c));
    }

    @Transactional
    public void eliminar(Long organizacionId, Long competicionId, Long categoriaId) {
        Competicion competicion = cargarEditable(organizacionId, competicionId);
        Categoria categoria = buscar(competicionId, categoriaId);
        // RF24: una categoría con equipos no se borra (renombrarla sí se puede)
        if (equipos.existsByCategoriaId(categoria.getId())) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.CATEGORIA_CON_EQUIPOS);
        }
        // RF4: con la inscripción abierta tiene que quedar al menos una categoría. La fila de la
        // competición está bloqueada, así que dos eliminaciones simultáneas se cuentan de una en una.
        if (competicion.getEstado() == EstadoCompeticion.INSCRIPCION_ABIERTA
                && categorias.countByCompeticionId(competicionId) == 1) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.ULTIMA_CATEGORIA);
        }
        categorias.delete(categoria);
    }

    private Competicion cargarEditable(Long organizacionId, Long competicionId) {
        Competicion competicion = acceso.cargarParaModificar(organizacionId, competicionId);
        acceso.comprobarEditable(competicion);
        return competicion;
    }

    /** Una categoría de otra competición se trata como inexistente. */
    private Categoria buscar(Long competicionId, Long categoriaId) {
        return categorias.findByIdAndCompeticionId(categoriaId, competicionId)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                        CodigoError.CATEGORIA_NO_ENCONTRADA));
    }

    /** RF24: se quitan los espacios de los extremos; el resto se guarda tal cual. */
    private String validarNombre(CategoriaRequest req) {
        String nombre = req == null || req.nombre() == null ? "" : req.nombre().strip();
        if (nombre.isEmpty()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.NOMBRE_CATEGORIA_VACIO);
        }
        if (nombre.length() > MAX_NOMBRE) {
            throw new NegocioException(HttpStatus.BAD_REQUEST,
                    CodigoError.NOMBRE_CATEGORIA_DEMASIADO_LARGO);
        }
        return nombre;
    }

    /**
     * Comprobación previa para dar un error limpio en el caso normal. La garantía real es el
     * índice único de la base de datos (RF23): si dos peticiones pasan esta comprobación a la
     * vez, una de ellas fallará en el INSERT y ManejadorErrores la traducirá al mismo código.
     */
    private void comprobarDuplicado(Long competicionId, String nombre, Long excluirId) {
        if (categorias.existsNombreEnCompeticion(competicionId, nombre, excluirId)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.CATEGORIA_DUPLICADA);
        }
    }

    private static CategoriaDto aDto(Categoria c) {
        return new CategoriaDto(c.getId(), c.getNombre());
    }
}
