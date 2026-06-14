package com.example.webcarniceria.domain.entities;

import com.example.webcarniceria.domain.enums.GrosorCorte;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Representa un ítem dentro de un pedido: qué producto, cuánto, cómo cortarlo y a qué precio.
 *
 * REGLA DE INMUTABILIDAD FINANCIERA (crítica):
 * El campo 'precioUnitarioMomentoCompra' captura el precio de venta del producto
 * en el instante exacto en que se confirma el pedido. Este valor es DEFINITIVO e
 * INVARIABLE. Si el precio del producto sube o baja mañana, los pedidos pasados
 * deben reflejar el precio al que REALMENTE se vendió. Esto es un requisito contable
 * y legal. La anotación 'updatable = false' en la columna lo garantiza a nivel JPA.
 */
@Entity
@Table(name = "detalles_pedido", indexes = {
        // Consulta frecuente: todos los detalles de un pedido específico
        @Index(name = "idx_detalle_pedido_id", columnList = "pedido_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DetallePedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Pedido al que pertenece este detalle.
     * LAZY: al cargar un Pedido no se necesitan automáticamente todos sus detalles
     * en todos los contextos; se carga explícitamente cuando se requiere.
     */
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    /**
     * Producto referenciado. EAGER justificado: al mostrar el detalle de un pedido
     * SIEMPRE se necesita el nombre del producto para que el listado sea legible.
     */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    /**
     * Cantidad solicitada en la unidad del producto (KG, LIBRA o UNIDAD).
     * Para carnes: es el peso ESTIMADO por el cliente (ej: 1.500 KG).
     * Puede diferir del peso real tras el pesaje — esa diferencia impacta
     * el totalReal del pedido, pero NO modifica este campo (es la solicitud del cliente).
     * Precisión de 3 decimales para pesaje fino en gramos.
     */
    @NotNull(message = "La cantidad solicitada no puede ser nula")
    @DecimalMin(value = "0.001", message = "La cantidad debe ser mayor a cero")
    @Digits(integer = 8, fraction = 3)
    @Column(name = "cantidad_solicitada", nullable = false, precision = 11, scale = 3)
    private BigDecimal cantidadSolicitada;

    /**
     * Especificación de corte solicitada por el cliente.
     * Null para productos de tipo UNIDAD (embutidos, paquetes), ya que no se cortan.
     * Para KG y LIBRA: si el cliente no especifica, el servicio asigna NORMAL.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "grosor_corte", length = 10)
    private GrosorCorte grosorCorte;

    /**
     * ═══════════════════════════════════════════════════════════
     * CAMPO CRÍTICO — INMUTABILIDAD FINANCIERA GARANTIZADA
     * ═══════════════════════════════════════════════════════════
     * Precio unitario del producto en el MOMENTO EXACTO de la compra.
     * Se copia desde Producto.precioVenta al confirmar el pedido.
     * 'updatable = false' prohíbe a JPA modificarlo en cualquier UPDATE posterior.
     * 'nullable = false' garantiza que ningún pedido quede sin precio registrado.
     *
     * Este campo convierte el sistema en un registro contable auditaable:
     * siempre se puede reconstruir exactamente cuánto pagó un cliente y por qué.
     */
    @NotNull(message = "El precio unitario al momento de la compra es obligatorio")
    @DecimalMin(value = "0.00", inclusive = false, message = "El precio unitario debe ser mayor a cero")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "precio_unitario_momento_compra",
            nullable = false,
            updatable = false,   // JPA nunca genera UPDATE sobre este campo
            precision = 12,
            scale = 2)
    private BigDecimal precioUnitarioMomentoCompra;

    /**
     * Subtotal de esta línea: cantidadSolicitada × precioUnitarioMomentoCompra.
     * Calculado y persistido por PedidoService al confirmar el pedido para evitar
     * recalcular en cada lectura. BigDecimal obligatorio — es un campo monetario.
     */
    @NotNull(message = "El subtotal no puede ser nulo")
    @DecimalMin(value = "0.00", message = "El subtotal no puede ser negativo")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;
}