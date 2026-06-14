package com.example.webcarniceria.domain.enums;

/**
 * Define la unidad de medida bajo la cual se comercializa un producto.
 * Impacta directamente cómo se interpreta la cantidad en DetallePedido
 * y cómo se descuenta el stock en Producto.
 */
public enum TipoUnidad {

    /**
     * El producto se vende y pesa en kilogramos.
     * Usado para cortes de res, cerdo, pollo, etc.
     * El stock se almacena con hasta 3 decimales de precisión.
     */
    KG,

    /**
     * El producto se vende por libras (1 libra = 0.453592 kg).
     * Se mantendrá la conversión a KG al descontar del stock
     * para garantizar consistencia interna del inventario.
     */
    LIBRA,

    /**
     * El producto se vende por unidad entera (embutidos, paquetes, etc.).
     * El stock se maneja como número entero aunque se almacene en BigDecimal
     * para uniformidad del modelo de datos.
     */
    UNIDAD
}