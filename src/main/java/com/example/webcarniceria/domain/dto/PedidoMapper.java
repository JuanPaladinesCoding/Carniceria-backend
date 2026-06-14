package com.example.webcarniceria.domain.dto;

import com.example.webcarniceria.domain.entities.DetallePedido;
import com.example.webcarniceria.domain.entities.Pedido;
import com.example.webcarniceria.domain.entities.ZonaEnvio;

import java.util.List;

/**
 * Convierte entidades de pedido a sus DTOs de respuesta.
 *
 * IMPORTANTE: estos métodos DEBEN invocarse dentro de una transacción activa
 * (métodos @Transactional del servicio). Al acceder aquí a las relaciones
 * perezosas (zonaEnvio, detalles, producto), Hibernate las inicializa mientras
 * la sesión sigue abierta. El DTO resultante es un objeto plano sin proxies,
 * que luego Jackson serializa sin riesgo de LazyInitializationException.
 *
 * Se implementa con métodos estáticos porque el mapeo no tiene estado ni
 * dependencias; es una transformación pura de datos.
 */
public final class PedidoMapper {

    private PedidoMapper() {
        // Clase de utilidad: no se instancia.
    }

    /** Convierte un Pedido completo a su DTO de respuesta. */
    public static PedidoResponse toResponse(Pedido pedido) {
        if (pedido == null) {
            return null;
        }

        // Zona de envío aplanada (null-safe: puede no haber zona en retiro en tienda)
        ZonaEnvio zona = pedido.getZonaEnvio();
        Long zonaId = (zona != null) ? zona.getId() : null;
        String zonaNombre = (zona != null) ? zona.getNombreZona() : null;

        // usuarioId aplanado (null para guest checkout)
        var usuario = pedido.getUsuario();
        var usuarioId = (usuario != null) ? usuario.getId() : null;

        // Mapear cada línea de detalle a su DTO
        List<DetallePedidoResponse> detalles = pedido.getDetalles().stream()
                .map(PedidoMapper::toDetalleResponse)
                .toList();

        return new PedidoResponse(
                pedido.getId(),
                pedido.getCodigoPedido(),
                usuarioId,
                pedido.getNombreCliente(),
                pedido.getTelefonoCliente(),
                pedido.getDireccionEntrega(),
                zonaId,
                zonaNombre,
                pedido.getCostoEnvio(),
                pedido.getTotalEstimado(),
                pedido.getTotalReal(),
                pedido.getCashbackUtilizado(),
                pedido.getCashbackGenerado(),
                pedido.getMetodoPago(),
                pedido.getEstadoPago(),
                pedido.getReferenciaPagoPayphone(),
                pedido.getEstadoPedido(),
                pedido.getFechaCreacion(),
                pedido.getBloqueHorarioEntrega(),
                detalles
        );
    }

    /** Convierte una línea de detalle a su DTO, aplanando los datos del producto. */
    private static DetallePedidoResponse toDetalleResponse(DetallePedido detalle) {
        var producto = detalle.getProducto();
        return new DetallePedidoResponse(
                detalle.getId(),
                (producto != null) ? producto.getId() : null,
                (producto != null) ? producto.getNombre() : null,
                (producto != null) ? producto.getSku() : null,
                (producto != null) ? producto.getTipoUnidad() : null,
                detalle.getCantidadSolicitada(),
                detalle.getGrosorCorte(),
                detalle.getPrecioUnitarioMomentoCompra(),
                detalle.getSubtotal()
        );
    }
}