package com.example.webcarniceria.domain.enums;

/**
 * Tipo de documento de identificación del cliente, según el catálogo del SRI.
 * - CEDULA: persona natural ecuatoriana (10 dígitos).
 * - RUC: persona con actividad económica (13 dígitos).
 * - PASAPORTE: extranjeros sin cédula.
 * - CONSUMIDOR_FINAL: ventas sin identificación (99999999999999).
 */
public enum TipoIdentificacion {
    CEDULA,
    RUC,
    PASAPORTE,
    CONSUMIDOR_FINAL
}