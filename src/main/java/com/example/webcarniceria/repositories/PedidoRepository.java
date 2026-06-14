package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Pedido;
import com.example.webcarniceria.domain.enums.EstadoPedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Acceso a datos de pedidos.
 * Las queries están optimizadas para los dos flujos principales:
 * 1. Panel admin: ver todos los pedidos filtrados por estado.
 * 2. Cliente: ver su historial de pedidos.
 */
@Repository
public interface PedidoRepository extends JpaRepository<Pedido, UUID> {

    /** Panel admin: todos los pedidos filtrados por estado con paginación.
     *  Estado null = todos los estados (para la vista general del admin). */
    @Query("SELECT p FROM Pedido p WHERE (:estado IS NULL OR p.estadoPedido = :estado) " +
            "ORDER BY p.fechaCreacion DESC")
    Page<Pedido> findByEstadoOptional(@Param("estado") EstadoPedido estado, Pageable pageable);

    /** Historial de pedidos de un cliente registrado ordenado por fecha. */
    Page<Pedido> findByUsuarioIdOrderByFechaCreacionDesc(UUID usuarioId, Pageable pageable);

    /** Seguimiento por código legible — el cliente consulta desde WhatsApp o email.
     *  No requiere autenticación, pero el código es suficientemente opaco. */
    Optional<Pedido> findByCodigoPedido(String codigoPedido);

    /**
     * Idempotencia: busca un pedido ya creado con esta clave de idempotencia.
     * Si existe, significa que esta misma compra ya se procesó (doble clic,
     * reintento de red) y el servicio debe devolver ese pedido en vez de
     * crear un duplicado.
     *
     * Usa JOIN FETCH para traer zonaEnvio y detalles ya cargados en la misma
     * consulta. Sin esto, al devolver el pedido y serializarlo a JSON con la
     * sesión de Hibernate ya cerrada (open-in-view=false), se produciría
     * LazyInitializationException sobre esas relaciones perezosas.
     * LEFT JOIN porque zonaEnvio puede ser null (retiro en tienda).
     */
    @Query("SELECT DISTINCT p FROM Pedido p " +
            "LEFT JOIN FETCH p.zonaEnvio " +
            "LEFT JOIN FETCH p.detalles " +
            "WHERE p.idempotencyKey = :idempotencyKey")
    Optional<Pedido> findByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    /** Pedidos activos del día para el dashboard del admin (excluye terminales). */
    @Query("SELECT p FROM Pedido p WHERE p.fechaCreacion >= :inicioDia " +
            "AND p.estadoPedido NOT IN ('ENTREGADO', 'CANCELADO') " +
            "ORDER BY p.fechaCreacion ASC")
    java.util.List<Pedido> findPedidosActivosDelDia(@Param("inicioDia") LocalDateTime inicioDia);

    /** Conteo de pedidos por estado para las tarjetas del dashboard admin. */
    long countByEstadoPedido(EstadoPedido estado);

    /** Último número de pedido del día para generar el código correlativo.
     *  Ej: si hoy hay 5 pedidos, el siguiente código será PED-20250610-0006. */
    @Query("SELECT COUNT(p) FROM Pedido p WHERE p.fechaCreacion >= :inicioDia")
    long countPedidosDesde(@Param("inicioDia") LocalDateTime inicioDia);

    /** Pedidos entregados en un rango de fechas para el resumen diario de ventas. */
    @Query("SELECT p FROM Pedido p WHERE p.estadoPedido = 'ENTREGADO' " +
            "AND p.fechaCreacion BETWEEN :inicio AND :fin")
    java.util.List<Pedido> findEntregadosEntreFechas(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin);
}