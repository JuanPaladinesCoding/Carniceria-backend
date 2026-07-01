package com.example.webcarniceria.domain.enums;

/**
 * Estado de la factura ante el SRI. Reservado para la futura integración.
 * Por ahora todas las facturas quedan en NO_ENVIADA (comprobante interno).
 */
public enum EstadoSri {
    NO_ENVIADA,
    PENDIENTE,
    AUTORIZADA,
    RECHAZADA
}