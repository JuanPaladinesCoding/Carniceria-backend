package com.example.webcarniceria.domain.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Registra pérdidas de inventario que NO corresponden a ventas reales.
 * Ejemplos: producto vencido, rotura de cadena de frío, error de pesaje,
 * recortes de preparación, merma natural por deshidratación.
 *
 * Su propósito es permitir al ADMIN ajustar el stock sin contaminar
 * el historial de ventas con descuentos falsos. InventarioService
 * aplica la merma descontando stockActual en Producto, pero el registro
 * queda aquí como auditoría de por qué bajó el stock.
 */
@Entity
@Table(name = "mermas", indexes = {
        // Auditoría por producto: ¿cuánto se ha perdido de este producto?
        @Index(name = "idx_merma_producto", columnList = "producto_id"),
        // Trazabilidad por usuario: ¿quién registró esta merma?
        @Index(name = "idx_merma_usuario", columnList = "usuario_id"),
        // Reportes por rango de fechas: mermas del mes, de la semana, etc.
        @Index(name = "idx_merma_fecha", columnList = "fecha")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Merma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Producto afectado por la pérdida.
     * EAGER: al listar mermas siempre se necesita el nombre del producto.
     */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    /**
     * Cantidad perdida en la unidad del producto (KG, LIBRA o UNIDAD).
     * BigDecimal con 3 decimales para consistencia con el campo stockActual
     * de Producto. InventarioService descuenta este valor del stock al persistir.
     */
    @NotNull(message = "La cantidad perdida no puede ser nula")
    @DecimalMin(value = "0.001", message = "La cantidad perdida debe ser mayor a cero")
    @Digits(integer = 8, fraction = 3)
    @Column(name = "cantidad_perdida", nullable = false, precision = 11, scale = 3)
    private BigDecimal cantidadPerdida;

    /**
     * Descripción obligatoria del motivo de la pérdida para auditoría.
     * Ej: "Producto vencido 10/06/2025", "Rotura de cadena de frío - corte de luz",
     *     "Merma natural por deshidratación - lomo de res".
     */
    @NotBlank(message = "El motivo de la merma es obligatorio")
    @Size(max = 500, message = "El motivo no puede superar los 500 caracteres")
    @Column(name = "motivo", nullable = false, length = 500)
    private String motivo;

    /**
     * Timestamp de cuándo ocurrió o fue detectada la pérdida.
     * Se establece automáticamente en @PrePersist pero puede ser ajustado
     * si el admin registra una merma que ocurrió horas antes.
     */
    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    /**
     * Usuario ADMIN o responsable que registró la merma en el sistema.
     * LAZY: dato de auditoría; no se necesita en el flujo transaccional normal.
     * nullable = true: soporta registros automáticos por el sistema (sin usuario humano).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = true)
    private Usuario registradoPor;

    @PrePersist
    protected void antesDeInsertar() {
        if (this.fecha == null) {
            this.fecha = LocalDateTime.now();
        }
    }
}