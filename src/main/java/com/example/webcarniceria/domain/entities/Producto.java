package com.example.webcarniceria.domain.entities;

import com.example.webcarniceria.domain.enums.TipoUnidad;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Núcleo del catálogo de productos.
 * Soporta tanto productos cárnicos (vendidos por KG o LIBRA) como
 * embutidos y fiambres (vendidos por UNIDAD), diferenciados por TipoUnidad.
 *
 * Decisiones críticas de diseño:
 * - UUID como PK: evita exposición de volumen de negocio y permite distribución futura.
 * - BigDecimal para TODOS los campos monetarios y de peso: cero tolerancia a errores
 *   de redondeo binario en transacciones financieras (IEEE 754 es inadmisible aquí).
 * - precioCosto se almacena para calcular márgenes en reportes del ADMIN,
 *   pero NUNCA se expone en los DTOs públicos del cliente.
 */
@Entity
@Table(name = "productos", indexes = {
        // Índice sobre SKU para búsquedas rápidas por código en el panel de admin
        @Index(name = "idx_producto_sku", columnList = "sku", unique = true),
        // Índice sobre categoria_id: consulta más frecuente del catálogo público
        @Index(name = "idx_producto_categoria", columnList = "categoria_id"),
        // Índice compuesto para el filtro más común: activos por categoría
        @Index(name = "idx_producto_activo_categoria", columnList = "activo, categoria_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false, columnDefinition = "UUID")
    private UUID id;

    /**
     * Relación Many-to-One con Categoria.
     * EAGER loading justificado: al mostrar un producto SIEMPRE se necesita
     * el nombre de su categoría. Evita una segunda query en el 100% de los casos.
     */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @NotBlank(message = "El nombre del producto no puede estar vacío")
    @Size(max = 150, message = "El nombre no puede superar los 150 caracteres")
    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @Size(max = 1000, message = "La descripción no puede superar los 1000 caracteres")
    @Column(name = "descripcion", length = 1000)
    private String descripcion;

    /**
     * Código único de producto para gestión interna de inventario.
     * Ej: "RES-LOMO-001", "EMB-SALCHICH-002".
     */
    @NotBlank(message = "El SKU no puede estar vacío")
    @Size(max = 80, message = "El SKU no puede superar los 80 caracteres")
    @Column(name = "sku", nullable = false, unique = true, length = 80)
    private String sku;

    /**
     * URL de la imagen del producto almacenada en el servicio de archivos (S3, Cloudinary, etc.).
     * La entidad solo guarda la referencia, no los bytes de la imagen.
     */
    @Column(name = "imagen_url", length = 500)
    private String imagenUrl;

    /**
     * Define cómo se mide y cobra este producto.
     * Impacta la UI del cliente (mostrar "precio por kg" vs "precio por unidad")
     * y la lógica de descuento de stock en el servicio.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_unidad", nullable = false, length = 10)
    private TipoUnidad tipoUnidad;

    /**
     * Precio de adquisición al proveedor. Usado exclusivamente para
     * cálculo de márgenes en reportes del ADMIN.
     * NUNCA debe exponerse en endpoints públicos o DTOs de cliente.
     * Precisión: 10 dígitos totales, 2 decimales. Cubre hasta $99,999,999.99.
     */
    @NotNull(message = "El precio de costo no puede ser nulo")
    @DecimalMin(value = "0.00", inclusive = false, message = "El precio de costo debe ser mayor a cero")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "precio_costo", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioCosto;

    /**
     * Precio al público. Es el valor que verá el cliente y que se copiará
     * inmutablemente en DetallePedido.precioUnitarioMomentoCompra al crear un pedido.
     * Misma precisión que precioCosto para consistencia contable.
     */
    @NotNull(message = "El precio de venta no puede ser nulo")
    @DecimalMin(value = "0.00", inclusive = false, message = "El precio de venta debe ser mayor a cero")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "precio_venta", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioVenta;

    /**
     * Stock disponible expresado en la unidad del producto (KG, LIBRA o UNIDAD).
     * Precisión de 3 decimales para soportar pesaje fino (ej: 1.250 KG restantes).
     * El servicio debe validar que stockActual >= 0 antes de confirmar un pedido.
     */
    @NotNull(message = "El stock actual no puede ser nulo")
    @DecimalMin(value = "0.000", message = "El stock no puede ser negativo")
    @Digits(integer = 8, fraction = 3)
    @Column(name = "stock_actual", nullable = false, precision = 11, scale = 3)
    private BigDecimal stockActual;

    /**
     * Umbral mínimo de stock que dispara una alerta al administrador.
     * Cuando stockActual <= stockMinimo, InventarioService debe notificar.
     */
    @NotNull(message = "El stock mínimo no puede ser nulo")
    @DecimalMin(value = "0.000", message = "El stock mínimo no puede ser negativo")
    @Digits(integer = 8, fraction = 3)
    @Column(name = "stock_minimo", nullable = false, precision = 11, scale = 3)
    private BigDecimal stockMinimo;

    /**
     * Indica si este producto admite selección de grosor de corte (FINO, NORMAL, GRUESO, ENTERO).
     * El administrador decide por producto: tiene sentido en cortes de carne (lomo, bistec),
     * pero NO en productos donde el corte es irrelevante (alitas, menudencias, embutidos por unidad).
     *
     * Cuando es false, el frontend oculta el selector de grosor y el pedido se registra
     * sin grosorCorte. Esta es la FUENTE DE VERDAD: la regla vive en la BD, no en el cliente.
     *
     * Por defecto true para no romper productos existentes en la migración.
     */
    @Column(name = "permite_corte", nullable = false, columnDefinition = "boolean default true")
    private boolean permiteCorte = true;

    /**
     * Borrado lógico: false = producto retirado del catálogo.
     * Un producto con pedidos históricos NUNCA puede ser eliminado físicamente
     * para preservar la inmutabilidad financiera de los registros pasados.
     */
    @Column(name = "activo", nullable = false)
    private boolean activo = true;
    /**
     * Tarifa de IVA aplicable al producto, como porcentaje entero.
     * En Ecuador: 0 para carnes frescas (canasta básica), 15 para embutidos/procesados.
     * Configurable por producto (el admin lo define). Default 0.
     * Se usará para el desglose de impuestos en la facturación.
     */
    @NotNull(message = "La tarifa de IVA no puede ser nula")
    @Min(value = 0, message = "La tarifa de IVA no puede ser negativa")
    @Column(name = "tarifa_iva", nullable = false, columnDefinition = "integer default 0")
    private Integer tarifaIva = 0;
}