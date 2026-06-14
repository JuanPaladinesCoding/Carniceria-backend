package com.example.webcarniceria.controllers;

import com.example.webcarniceria.domain.dto.ProductoPublicoDTO;
import com.example.webcarniceria.domain.entities.Categoria;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.services.CatalogoService;

import java.util.List;
import java.util.UUID;

/**
 * Endpoints públicos del catálogo de productos. No requieren autenticación.
 * Solo operaciones de lectura — las escrituras son exclusivas de AdminController.
 *
 * IMPORTANTE (seguridad): los productos se devuelven como ProductoPublicoDTO,
 * que OMITE el precioCosto. La entidad Producto nunca se serializa en estos
 * endpoints públicos para no filtrar el margen comercial del negocio.
 *
 * Base path: /api/catalogo
 */
@RestController
@RequestMapping("/api/catalogo")
@RequiredArgsConstructor
public class CatalogoController {

    private final CatalogoService cataloService;

    /**
     * GET /api/catalogo/categorias
     * Lista las categorías activas que tienen al menos un producto.
     * Usado para construir el menú de navegación del frontend.
     */
    @GetMapping("/categorias")
    public ResponseEntity<List<Categoria>> listarCategorias() {
        return ResponseEntity.ok(cataloService.listarCategoriasPublicas());
    }

    /**
     * GET /api/catalogo/productos?page=0&size=12
     * Catálogo completo paginado. Tamaño de página por defecto: 12.
     */
    @GetMapping("/productos")
    public ResponseEntity<Page<ProductoPublicoDTO>> listarProductos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_PUBLICO);
        return ResponseEntity.ok(cataloService.listarCatalogoPublico(pageable));
    }

    /**
     * GET /api/catalogo/productos/categoria/{categoriaId}?page=0&size=12
     * Productos filtrados por categoría. Usado en la vista de sección.
     */
    @GetMapping("/productos/categoria/{categoriaId}")
    public ResponseEntity<Page<ProductoPublicoDTO>> listarPorCategoria(
            @PathVariable Long categoriaId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_PUBLICO);
        return ResponseEntity.ok(cataloService.listarPorCategoria(categoriaId, pageable));
    }

    /**
     * GET /api/catalogo/productos/buscar?q=lomo&page=0&size=12
     * Búsqueda de texto libre en nombre y descripción de productos activos.
     */
    @GetMapping("/productos/buscar")
    public ResponseEntity<Page<ProductoPublicoDTO>> buscar(
            @RequestParam("q") String termino,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_PUBLICO);
        return ResponseEntity.ok(cataloService.buscarEnCatalogo(termino, pageable));
    }

    /**
     * GET /api/catalogo/productos/{id}
     * Detalle de un producto para la página de producto individual.
     */
    @GetMapping("/productos/{id}")
    public ResponseEntity<ProductoPublicoDTO> obtenerProducto(@PathVariable UUID id) {
        return ResponseEntity.ok(cataloService.obtenerProductoPublico(id));
    }
}