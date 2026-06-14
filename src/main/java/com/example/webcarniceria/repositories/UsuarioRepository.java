package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Acceso a datos de usuarios del sistema.
 * La query más crítica es findByCorreoElectronico — Spring Security
 * la llama en CADA validación de token JWT.
 */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    /** Autenticación: Spring Security carga el usuario por correo.
     *  El índice idx_usuario_correo garantiza que esta query sea O(log n). */
    Optional<Usuario> findByCorreoElectronicoAndActivoTrue(String correoElectronico);

    /** Validación de unicidad antes del registro para dar error descriptivo
     *  antes de que la BD lance una excepción de constraint. */
    boolean existsByCorreoElectronico(String correoElectronico);

    /** Lista de clientes para el panel admin con paginación. */
    @Query("SELECT u FROM Usuario u JOIN u.roles r WHERE r.nombre = 'ROLE_CUSTOMER' " +
            "AND (:busqueda IS NULL " +
            "OR LOWER(u.nombre) LIKE LOWER(CONCAT('%', CAST(:busqueda AS string), '%')) " +
            "OR LOWER(u.correoElectronico) LIKE LOWER(CONCAT('%', CAST(:busqueda AS string), '%'))) " +
            "ORDER BY u.fechaCreacion DESC")
    Page<Usuario> findClientes(@Param("busqueda") String busqueda, Pageable pageable);

    /**
     * Suma (o resta, con monto negativo) al saldo de cashback SIN condición.
     * Se usa SOLO para DEVOLVER cashback (montos positivos), donde nunca hay
     * problema de quedar negativo.
     */
    @Modifying
    @Query("UPDATE Usuario u SET u.saldoCashback = u.saldoCashback + :monto WHERE u.id = :id")
    void actualizarSaldoCashback(@Param("id") UUID id, @Param("monto") BigDecimal monto);

    /**
     * Débito ATÓMICO de cashback al redimirlo en un pedido.
     *
     * La condición "AND u.saldoCashback >= :monto" garantiza que el saldo y
     * el descuento se evalúan en una sola sentencia indivisible. Si dos
     * pedidos del mismo usuario intentan gastar el mismo saldo a la vez,
     * solo uno cumple la condición; el otro afecta 0 filas. Imposible dejar
     * el saldo de cashback en negativo.
     *
     * Devuelve filas afectadas: 1 = se debitó, 0 = saldo insuficiente.
     */
    @Modifying
    @Query("UPDATE Usuario u SET u.saldoCashback = u.saldoCashback - :monto " +
            "WHERE u.id = :id AND u.saldoCashback >= :monto")
    int debitarCashbackSiHay(@Param("id") UUID id, @Param("monto") BigDecimal monto);

    /** Consulta del saldo actual sin cargar el objeto Usuario completo. */
    @Query("SELECT u.saldoCashback FROM Usuario u WHERE u.id = :id")
    Optional<BigDecimal> findSaldoCashbackById(@Param("id") UUID id);
}