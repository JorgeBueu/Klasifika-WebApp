package com.klasifika.repository;

import com.klasifika.entity.Competicion;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompeticionRepository extends JpaRepository<Competicion, Long> {

    List<Competicion> findByOrganizacionIdOrderByFechaEventoDesc(Long organizacionId);

    Optional<Competicion> findByIdAndOrganizacionId(Long id, Long organizacionId);

    /** SELECT ... FOR UPDATE: bloquea la fila hasta el fin de la transacción (RF34). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competicion c where c.id = :id and c.organizacion.id = :orgId")
    Optional<Competicion> findParaModificar(@Param("id") Long id, @Param("orgId") Long orgId);

    /**
     * Igual que findParaModificar, pero sin filtrar por organización: lo usan las operaciones de
     * inscripción que parten de un código de equipo o de una sesión de participante (D5, D6).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competicion c where c.id = :id")
    Optional<Competicion> findParaModificarPorId(@Param("id") Long id);

    /**
     * Spec 011, P3: la competición de una dirección pública, con su organización ya cargada (la
     * lectura pública devuelve su nombre y no hay sesión abierta que la cargue después).
     */
    @Query("select c from Competicion c join fetch c.organizacion where c.codigoPublico = :codigo")
    Optional<Competicion> findByCodigoPublico(@Param("codigo") String codigo);

    /**
     * Spec 011, P9: igual, con SELECT ... FOR UPDATE. Abrir el canal público y "Finalizar", "Publicar"
     * o "Eliminar" se toman el mismo bloqueo, así que van uno detrás de otro (lo usa la T2).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competicion c where c.codigoPublico = :codigo")
    Optional<Competicion> findParaModificarPorCodigoPublico(@Param("codigo") String codigo);

    /** Comprueba nombre duplicado en la organización; excluirId puede ser null (al crear). */
    @Query("""
            select count(c) > 0 from Competicion c
            where c.organizacion.id = :orgId
              and lower(trim(c.nombre)) = lower(:nombre)
              and (:excluirId is null or c.id <> :excluirId)
            """)
    boolean existsNombreEnOrganizacion(@Param("orgId") Long orgId, @Param("nombre") String nombre,
                                       @Param("excluirId") Long excluirId);

    /** Spec 012: candidatas al borrado (FINALIZADA y sin borrado). El plazo lo decide PlazoBorrado. */
    @Query("select new com.klasifika.repository.CandidataBorrado(c.id, c.fechaFin) from Competicion c "
            + "where c.estado = com.klasifika.entity.EstadoCompeticion.FINALIZADA and c.fechaBorradoDatos is null")
    List<CandidataBorrado> candidatasBorrado();

    /** Último paso de la eliminación (D5): cuando ya no cuelga nada de la competición. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Competicion c where c.id = :id")
    int borrarPorId(@Param("id") Long id);
}
