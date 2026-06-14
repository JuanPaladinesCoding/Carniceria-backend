package com.example.webcarniceria.domain.dto;

import com.example.webcarniceria.domain.enums.GrosorCorte;
import com.example.webcarniceria.domain.enums.TipoUnidad;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO plano de una línea de detalle de pedido.
 *
 * Aplana los datos del producto (nombre, sku, tipoUnidad) en lugar de exponer
 * la entidad Producto completa. Esto evita LazyInitializationException al
 * serializar y desacopla la respuesta de la estructura interna de la entidad.
 *
 * tipoUnidad se añade porque el frontend lo necesita para mostrar la unidad
 * correcta ("lb", "u", "kg") junto a la cantidad en la pantalla de seguimiento.
 */
public record DetallePedidoResponse(
        Long id,
        UUID productoId,
        String productoNombre,
        String productoSku,
        TipoUnidad tipoUnidad,
        BigDecimal cantidadSolicitada,
        GrosorCorte grosorCorte,
        BigDecimal precioUnitarioMomentoCompra,
        BigDecimal subtotal
) {}