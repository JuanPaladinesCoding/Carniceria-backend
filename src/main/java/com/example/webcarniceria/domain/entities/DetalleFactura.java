package com.example.webcarniceria.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

/**
 * Línea de detalle de una factura. Guarda una COPIA inmutable de los datos
 * facturados (descripción, cantidad, precio, IVA) en el momento de emisión.
 *
 * No referencia al Producto vivo: una factura es un documento contable que debe
 * conservar exactamente lo que se facturó, aunque el producto cambie después.
 */
@Entity
@Table(name = "detalles_factura", indexes = {
        @Index(name = "idx_detalle_factura_id", columnList = "factura_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DetalleFactura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "factura_id", nullable = false)
    private Factura factura;

    /** Descripción del producto (copiada del nombre del producto). */
    @Column(name = "descripcion", nullable = false, length = 200)
    private String descripcion;

    @Column(name = "cantidad", nullable = false, precision = 11, scale = 3)
    private BigDecimal cantidad;

    /** Precio unitario sin impuestos. */
    @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioUnitario;

    /** Tarifa de IVA aplicada (0 o 15). */
    @Column(name = "tarifa_iva", nullable = false)
    private Integer tarifaIva;

    /** Subtotal de la línea sin IVA (cantidad × precioUnitario). */
    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    /** Valor del IVA de esta línea (subtotal × tarifaIva / 100). */
    @Column(name = "valor_iva", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorIva;

    /** Total de la línea (subtotal + valorIva). */
    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total;
}