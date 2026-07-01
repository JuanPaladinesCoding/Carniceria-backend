package com.example.webcarniceria.services;

import com.example.webcarniceria.domain.dto.ProductoPublicoDTO;
import com.example.webcarniceria.domain.entities.Categoria;
import com.example.webcarniceria.domain.entities.Producto;
import com.example.webcarniceria.domain.enums.TipoUnidad;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.webcarniceria.repositories.CategoriaRepository;
import com.example.webcarniceria.repositories.ProductoRepository;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.UUID;

/**
 * Gestiona el catálogo público y la administración de productos y categorías.
 * Separa la lógica de negocio (validaciones, slugs, stock) de la capa de acceso a datos.
 */
@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;

    // ═══════════════════════════════════════════════════════════
    // CATEGORÍAS
    // ═══════════════════════════════════════════════════════════

    /**
     * Retorna categorías activas que tienen al menos un producto activo.
     * Usado en el menú de navegación del catálogo público.
     */
    @Transactional(readOnly = true)
    public List<Categoria> listarCategoriasPublicas() {
        return categoriaRepository.findAllActivasConProductos();
    }

    /**
     * Lista todas las categorías activas para el panel admin (sin filtro de productos).
     */
    @Transactional(readOnly = true)
    public List<Categoria> listarTodasCategorias() {
        return categoriaRepository.findByActivoTrueOrderByNombreAsc();
    }

    /**
     * Crea una nueva categoría generando el slug automáticamente desde el nombre.
     *
     * @throws IllegalArgumentException si el nombre ya existe
     */
    @Transactional
    public Categoria crearCategoria(String nombre, String descripcion) {
        if (categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, -1L)) {
            throw new IllegalArgumentException(
                    "Ya existe una categoría con el nombre: " + nombre);
        }

        String slug = generarSlug(nombre);
        validarUnicidadSlug(slug, -1L);

        Categoria categoria = new Categoria();
        categoria.setNombre(nombre);
        categoria.setDescripcion(descripcion);
        categoria.setSlug(slug);
        return categoriaRepository.save(categoria);
    }
    /**
     * Actualiza nombre y descripción de una categoría existente.
     * Regenera el slug si el nombre cambió, validando que no colisione.
     *
     * @throws IllegalArgumentException si no existe o el nuevo nombre/slug ya está en uso
     */
    @Transactional
    public Categoria actualizarCategoria(Long id, String nombre, String descripcion) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Categoría no encontrada con ID: " + id));

        // Validar que el nombre no choque con OTRA categoría (excluyendo la actual)
        if (categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new IllegalArgumentException(
                    "Ya existe otra categoría con el nombre: " + nombre);
        }

        categoria.setNombre(nombre);
        categoria.setDescripcion(descripcion);

        // Si el nombre cambió, regenerar el slug y validar su unicidad
        String nuevoSlug = generarSlug(nombre);
        if (!nuevoSlug.equals(categoria.getSlug())) {
            validarUnicidadSlug(nuevoSlug, id);
            categoria.setSlug(nuevoSlug);
        }

        return categoriaRepository.save(categoria);
    }

    /**
     * Desactiva una categoría (borrado lógico).
     * Los productos de la categoría no se desactivan automáticamente —
     * el admin debe gestionarlos por separado.
     */
    @Transactional
    public void desactivarCategoria(Long id) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Categoría no encontrada con ID: " + id));
        categoria.setActivo(false);
        categoriaRepository.save(categoria);
    }

    // ═══════════════════════════════════════════════════════════
    // PRODUCTOS — CATÁLOGO PÚBLICO
    // ═══════════════════════════════════════════════════════════
    //
    // Todos estos métodos devuelven ProductoPublicoDTO (no la entidad Producto)
    // para NO exponer precioCosto al público. La conversión a DTO ocurre dentro
    // de la transacción, con la sesión de Hibernate abierta, de modo que la
    // relación categoria (EAGER) se lee sin problemas y no se filtran campos
    // internos (precioCosto, activo, stockMinimo).

    /**
     * Catálogo público paginado. Solo productos activos.
     */
    @Transactional(readOnly = true)
    public Page<ProductoPublicoDTO> listarCatalogoPublico(Pageable pageable) {
        return productoRepository.findByActivoTrueOrderByCategoriaIdAscNombreAsc(pageable)
                .map(ProductoPublicoDTO::desde);
    }

    /**
     * Catálogo público filtrado por categoría.
     */
    @Transactional(readOnly = true)
    public Page<ProductoPublicoDTO> listarPorCategoria(Long categoriaId, Pageable pageable) {
        return productoRepository.findByCategoriaIdAndActivoTrue(categoriaId, pageable)
                .map(ProductoPublicoDTO::desde);
    }

    /**
     * Búsqueda de texto libre en el catálogo público.
     */
    @Transactional(readOnly = true)
    public Page<ProductoPublicoDTO> buscarEnCatalogo(String termino, Pageable pageable) {
        return productoRepository.buscarEnCatalogoPublico(termino, pageable)
                .map(ProductoPublicoDTO::desde);
    }

    /**
     * Detalle de un producto activo por su ID, en versión pública (sin precioCosto).
     *
     * @throws IllegalArgumentException si el producto no existe o está inactivo
     */
    @Transactional(readOnly = true)
    public ProductoPublicoDTO obtenerProductoPublico(UUID id) {
        Producto producto = productoRepository.findById(id)
                .filter(Producto::isActivo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado con ID: " + id));
        return ProductoPublicoDTO.desde(producto);
    }

    // ═══════════════════════════════════════════════════════════
    // PRODUCTOS — PANEL ADMIN
    // ═══════════════════════════════════════════════════════════

    /**
     * Búsqueda admin: incluye productos inactivos, busca por nombre y SKU.
     * Devuelve la entidad completa (con precioCosto) — solo accesible con ROLE_ADMIN.
     */
    @Transactional(readOnly = true)
    public Page<Producto> buscarParaAdmin(String termino, Pageable pageable) {
        return productoRepository.buscarParaAdmin(termino, pageable);
    }

    /**
     * Detalle completo de un producto para el panel admin.
     * A diferencia del público, incluye inactivos y devuelve la entidad
     * completa (con precioCosto) — solo accesible con ROLE_ADMIN.
     */
    @Transactional(readOnly = true)
    public Producto obtenerProductoAdmin(UUID id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado con ID: " + id));
    }

    /**
     * Crea un nuevo producto validando SKU único y precio de venta > costo.
     *
     * @throws IllegalArgumentException si el SKU ya existe o el precio es inválido
     */
    @Transactional

    public Producto crearProducto(Long categoriaId, String nombre, String descripcion,
                                  String sku, String imagenUrl, TipoUnidad tipoUnidad,
                                  BigDecimal precioCosto, BigDecimal precioVenta,
                                  BigDecimal stockInicial, BigDecimal stockMinimo,
                                  Boolean permiteCorte, Integer tarifaIva) {   // ← nuevo parámetro

        validarSku(sku, null);
        validarPrecios(precioCosto, precioVenta);

        Categoria categoria = categoriaRepository.findById(categoriaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Categoría no encontrada con ID: " + categoriaId));

        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setNombre(nombre);
        producto.setDescripcion(descripcion);
        producto.setSku(sku.toUpperCase().trim());
        producto.setImagenUrl(imagenUrl);
        producto.setTipoUnidad(tipoUnidad);
        producto.setPrecioCosto(precioCosto);
        producto.setPrecioVenta(precioVenta);
        producto.setStockActual(stockInicial);
        producto.setStockMinimo(stockMinimo);
        producto.setPermiteCorte(permiteCorte == null || permiteCorte);
        // IVA: si no se envía, por defecto 0 (carnes). El admin lo ajusta.
        producto.setTarifaIva(tarifaIva == null ? 0 : tarifaIva);   // ← nueva línea

        return productoRepository.save(producto);
    }

    /**
     * Actualiza los datos comerciales de un producto existente.
     */

    @Transactional
    public Producto actualizarProducto(UUID id, String nombre, String descripcion,
                                       String imagenUrl, BigDecimal precioCosto,
                                       BigDecimal precioVenta, BigDecimal stockMinimo,
                                       Boolean permiteCorte, Integer tarifaIva) {   // ← nuevo parámetro
        validarPrecios(precioCosto, precioVenta);

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado con ID: " + id));

        producto.setNombre(nombre);
        producto.setDescripcion(descripcion);
        producto.setImagenUrl(imagenUrl);
        producto.setPrecioCosto(precioCosto);
        producto.setPrecioVenta(precioVenta);
        producto.setStockMinimo(stockMinimo);
        if (permiteCorte != null) {
            producto.setPermiteCorte(permiteCorte);
        }
        // Solo se actualiza si se envía; null = se conserva el valor actual.
        if (tarifaIva != null) {
            producto.setTarifaIva(tarifaIva);   // ← nueva línea
        }

        return productoRepository.save(producto);
    }

    /**
     * Desactiva un producto (borrado lógico).
     * Los pedidos históricos con este producto conservan su integridad.
     */
    @Transactional
    public void desactivarProducto(UUID id) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado con ID: " + id));
        producto.setActivo(false);
        productoRepository.save(producto);
    }

    /**
     * Lista productos con stock por debajo del mínimo para alertas del admin.
     */
    @Transactional(readOnly = true)
    public List<Producto> obtenerProductosConStockBajo() {
        return productoRepository.findProductosConStockBajo();
    }

    // ═══════════════════════════════════════════════════════════
    // MÉTODOS PRIVADOS DE APOYO
    // ═══════════════════════════════════════════════════════════

    /**
     * Genera un slug URL-friendly desde un nombre.
     * "Res y Cerdo" → "res-y-cerdo", "Pollo 🐔" → "pollo"
     * Normaliza caracteres Unicode, elimina tildes, convierte a minúsculas
     * y reemplaza espacios y caracteres especiales con guiones.
     */
    private String generarSlug(String nombre) {
        return Normalizer.normalize(nombre, Normalizer.Form.NFD)
                .replaceAll("[\\p{InCombiningDiacriticalMarks}]", "")
                .toLowerCase()
                .trim()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("[\\s]+", "-");
    }

    private void validarUnicidadSlug(String slug, Long idExcluir) {
        if (categoriaRepository.existsBySlugAndIdNot(slug, idExcluir)) {
            throw new IllegalArgumentException(
                    "El slug '" + slug + "' ya está en uso por otra categoría.");
        }
    }

    private void validarSku(String sku, UUID idExcluir) {
        UUID idParaValidar = idExcluir != null ? idExcluir : UUID.fromString("00000000-0000-0000-0000-000000000000");
        if (productoRepository.existsBySkuAndIdNot(sku.toUpperCase().trim(), idParaValidar)) {
            throw new IllegalArgumentException("El SKU '" + sku + "' ya está en uso.");
        }
    }

    /**
     * El precio de venta siempre debe ser mayor al costo para garantizar
     * que el negocio no venda a pérdida por un error de entrada de datos.
     */
    private void validarPrecios(BigDecimal precioCosto, BigDecimal precioVenta) {
        if (precioVenta.compareTo(precioCosto) <= 0) {
            throw new IllegalArgumentException(
                    "El precio de venta debe ser mayor al precio de costo.");
        }
    }
}