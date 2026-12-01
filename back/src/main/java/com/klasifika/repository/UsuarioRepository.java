package com.klasifika.repository;

import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    boolean existsByOrganizacionIdAndRol(Long organizacionId, Rol rol);

    /**
     * Inicio de sesión (RF39): sin distinguir mayúsculas ni espacios de los extremos, igual que el
     * índice único uk_usuario_nombre_usuario (lower(trim(...))), así que como mucho hay uno.
     */
    @Query("select u from Usuario u where lower(trim(u.nombreUsuario)) = lower(trim(:nombre))")
    Optional<Usuario> buscarPorNombreNormalizado(@Param("nombre") String nombre);

    /** Comprobación previa del alta (RF2); la garantía real es el índice único. */
    @Query("select count(u) > 0 from Usuario u where lower(trim(u.nombreUsuario)) = lower(trim(:nombre))")
    boolean existeNombreNormalizado(@Param("nombre") String nombre);

    List<Usuario> findByOrganizacionIdAndRolOrderByNombreCompletoAsc(Long organizacionId, Rol rol);

    /**
     * SELECT ... FOR UPDATE de un MONITOR de la organización. Toda operación que afecta a un
     * monitor bloquea primero esta fila y después las de COMPETICION (D2, RF7).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id and u.organizacion.id = :orgId"
            + " and u.rol = com.klasifika.entity.Rol.MONITOR")
    Optional<Usuario> findParaModificar(@Param("id") Long id, @Param("orgId") Long organizacionId);
}
