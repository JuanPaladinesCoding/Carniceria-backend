package com.example.webcarniceria.domain.enums;

/**
 * Especificación del grosor de corte solicitado por el cliente para productos cárnicos.
 * Este campo es relevante únicamente cuando TipoUnidad = KG o LIBRA.
 * Para productos de TipoUnidad = UNIDAD (embutidos), este campo será null.
 */
public enum GrosorCorte {

    /**
     * Corte delgado. Ej: milanesas, carpaccio, lonchas para sándwich.
     */
    FINO,

    /**
     * Corte estándar/mediano. Opción predeterminada para la mayoría de los cortes.
     */
    NORMAL,

    /**
     * Corte grueso. Ej: chuletas, bistecs, cortes para parrilla.
     */
    GRUESO,

    /**
     * Sin corte: la pieza se entrega entera tal como viene del proveedor.
     * Usado cuando el cliente quiere procesar la carne en su domicilio.
     */
    ENTERO
}