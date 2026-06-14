package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Acceso a datos del catálogo de productos.
 * Contiene las queries más críticas del sistema: catálogo público,
 * alertas de stock e inventario del admin.
 */
@Repository
public interface ProductoRepository extends JpaRepository<Producto, UUID> {

    /** Catálogo público paginado: solo activos, ordenados por categoría y nombre.
     *  Pageable permite al frontend solicitar páginas de 12, 24, etc. productos. */
    Page<Producto> findByActivoTrueOrderByCategoriaIdAscNombreAsc(Pageable pageable);

    /** Catálogo filtrado por categoría para la vista de sección del frontend. */
    Page<Producto> findByCategoriaIdAndActivoTrue(Long categoriaId, Pageable pageable);

    /** Búsqueda de texto libre en el catálogo público (barra de búsqueda). */
    @Query("SELECT p FROM Producto p WHERE p.activo = true AND " +
            "(LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%')) OR " +
            " LOWER(p.descripcion) LIKE LOWER(CONCAT('%', :termino, '%')))")
    Page<Producto> buscarEnCatalogoPublico(@Param("termino") String termino, Pageable pageable);

    /** Búsqueda del admin: incluye inactivos, busca también por SKU. */
    @Query("SELECT p FROM Producto p WHERE " +
            "(LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%')) OR " +
            " LOWER(p.sku) LIKE LOWER(CONCAT('%', :termino, '%')))")
    Page<Producto> buscarParaAdmin(@Param("termino") String termino, Pageable pageable);

    /** Productos con stock por debajo del mínimo — alimenta las alertas del admin.
     *  Crítico para el negocio: un producto sin stock no puede venderse. */
    @Query("SELECT p FROM Producto p WHERE p.activo = true AND p.stockActual <= p.stockMinimo " +
            "ORDER BY (p.stockActual - p.stockMinimo) ASC")
    List<Producto> findProductosConStockBajo();

    /** Validación de unicidad de SKU al crear o actualizar un producto. */
    boolean existsBySkuAndIdNot(String sku, UUID id);

    /** Lookup por SKU para importaciones y gestión de inventario. */
    Optional<Producto> findBySku(String sku);

    /**
     * Descuento ATÓMICO de stock al confirmar un pedido.
     *
     * La condición "AND p.stockActual >= :cantidad" es la clave de la
     * seguridad ante concurrencia: la verificación de suficiencia y el
     * descuento ocurren en UNA sola sentencia SQL indivisible. La base de
     * datos bloquea la fila durante el UPDATE, así que si dos pedidos
     * compiten por el último kilo, solo uno cumple la condición y descuenta;
     * el otro afecta 0 filas.
     *
     * Devuelve el número de filas afectadas: 1 = se descontó con éxito,
     * 0 = no había stock suficiente (o el producto no existe). El servicio
     * revisa este valor y aborta la transacción si es 0. Imposible dejar
     * stock negativo, sin importar cuántas peticiones lleguen a la vez.
     */
    @Modifying
    @Query("UPDATE Producto p SET p.stockActual = p.stockActual - :cantidad " +
            "WHERE p.id = :id AND p.stockActual >= :cantidad")
    int descontarStockSiHay(@Param("id") UUID id, @Param("cantidad") BigDecimal cantidad);

    /** Restauración de stock al cancelar un pedido. Siempre suma, sin condición. */
    @Modifying
    @Query("UPDATE Producto p SET p.stockActual = p.stockActual + :cantidad WHERE p.id = :id")
    void restaurarStock(@Param("id") UUID id, @Param("cantidad") BigDecimal cantidad);
}