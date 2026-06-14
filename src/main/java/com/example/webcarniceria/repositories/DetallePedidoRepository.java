package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.DetallePedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Acceso a datos de los ítems de cada pedido.
 * Las queries de costo son las más importantes: permiten calcular
 * la ganancia bruta sin cargar todos los objetos en memoria.
 */
@Repository
public interface DetallePedidoRepository extends JpaRepository<DetallePedido, Long> {

    /** Carga todos los detalles de un pedido con su producto en una sola query
     *  usando JOIN FETCH para evitar el problema N+1 al mostrar el resumen del pedido. */
    @Query("SELECT d FROM DetallePedido d JOIN FETCH d.producto WHERE d.pedido.id = :pedidoId")
    List<DetallePedido> findByPedidoIdConProducto(@Param("pedidoId") UUID pedidoId);

    /** Calcula el costo total de los productos de un pedido para el resumen de ventas.
     *  Se usa al pasar el pedido a ENTREGADO para actualizar ResumenVentasDiario.
     *  Multiplica precioCosto × cantidadSolicitada para cada ítem del pedido. */
    @Query("SELECT COALESCE(SUM(d.cantidadSolicitada * p.precioCosto), 0) " +
            "FROM DetallePedido d JOIN d.producto p WHERE d.pedido.id = :pedidoId")
    BigDecimal calcularCostoPedido(@Param("pedidoId") UUID pedidoId);

    /** Producto más vendido por categoría para el reporte del admin.
     *  Agrupa por producto y suma las cantidades vendidas en pedidos entregados. */
    @Query("SELECT d.producto.id, d.producto.nombre, SUM(d.cantidadSolicitada) as totalVendido " +
            "FROM DetallePedido d WHERE d.pedido.estadoPedido = 'ENTREGADO' " +
            "AND d.producto.categoria.id = :categoriaId " +
            "GROUP BY d.producto.id, d.producto.nombre " +
            "ORDER BY totalVendido DESC")
    List<Object[]> findProductosMasVendidosPorCategoria(@Param("categoriaId") Long categoriaId);
}