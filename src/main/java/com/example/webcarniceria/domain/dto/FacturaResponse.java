package com.example.webcarniceria.domain.dto;

import com.example.webcarniceria.domain.entities.DetalleFactura;
import com.example.webcarniceria.domain.entities.Factura;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * DTO de respuesta para una factura completa.
 *
 * Se construye DENTRO de la transacción (en el servicio), leyendo los detalles
 * mientras la sesión de Hibernate está abierta, de modo que el objeto resultante
 * es plano y Jackson lo serializa sin LazyInitializationException.
 */
public record FacturaResponse(
        UUID id,
        String numeroFactura,
        LocalDateTime fechaEmision,

        // Emisor
        String emisorRuc,
        String emisorRazonSocial,
        String emisorDireccion,

        // Receptor
        String tipoIdentificacion,
        String numeroIdentificacion,
        String razonSocialComprador,
        String direccionComprador,
        String correoComprador,

        // Totales
        BigDecimal subtotal0,
        BigDecimal subtotal15,
        BigDecimal totalIva,
        BigDecimal total,
        String formaPago,
        String estado,

        // Vínculo con el pedido
        UUID pedidoId,
        String codigoPedido,

        // Estado SRI (reservado)
        String estadoSri,

        List<DetalleFacturaResponse> detalles
) {

    public record DetalleFacturaResponse(
            Long id,
            String descripcion,
            BigDecimal cantidad,
            BigDecimal precioUnitario,
            Integer tarifaIva,
            BigDecimal subtotal,
            BigDecimal valorIva,
            BigDecimal total
    ) {}

    /** Construye el DTO desde la entidad. Debe llamarse dentro de la transacción. */
    public static FacturaResponse desde(Factura f) {
        List<DetalleFacturaResponse> detalles = f.getDetalles().stream()
                .map(FacturaResponse::detalleDesde)
                .toList();

        return new FacturaResponse(
                f.getId(),
                f.getNumeroFactura(),
                f.getFechaEmision(),
                f.getEmisorRuc(),
                f.getEmisorRazonSocial(),
                f.getEmisorDireccion(),
                f.getTipoIdentificacion() != null ? f.getTipoIdentificacion().name() : null,
                f.getNumeroIdentificacion(),
                f.getRazonSocialComprador(),
                f.getDireccionComprador(),
                f.getCorreoComprador(),
                f.getSubtotal0(),
                f.getSubtotal15(),
                f.getTotalIva(),
                f.getTotal(),
                f.getFormaPago(),
                f.getEstado() != null ? f.getEstado().name() : null,
                f.getPedidoId(),
                f.getCodigoPedido(),
                f.getEstadoSri() != null ? f.getEstadoSri().name() : null,
                detalles
        );
    }

    private static DetalleFacturaResponse detalleDesde(DetalleFactura d) {
        return new DetalleFacturaResponse(
                d.getId(),
                d.getDescripcion(),
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getTarifaIva(),
                d.getSubtotal(),
                d.getValorIva(),
                d.getTotal()
        );
    }
}