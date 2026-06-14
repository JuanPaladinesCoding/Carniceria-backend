package com.example.webcarniceria.domain.dto;

import com.example.webcarniceria.domain.entities.Producto;
import com.example.webcarniceria.domain.enums.TipoUnidad;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO público de un producto para el catálogo (endpoints sin autenticación).
 *
 * SEGURIDAD — el motivo principal de este DTO:
 * La entidad Producto incluye 'precioCosto', el costo interno del negocio.
 * Si se serializa la entidad cruda en el catálogo público, cualquier visitante
 * anónimo puede leer el costo de cada producto y deducir el margen de ganancia.
 * Este DTO expone SOLO los campos que el cliente necesita ver y OMITE:
 *   - precioCosto  (margen comercial — sensible)
 *   - activo       (dato interno de gestión)
 *   - stockMinimo  (umbral interno de reposición)
 *
 * Se incluye 'categoria' de forma aplanada (id, nombre, slug) para que el
 * frontend pueda mostrar y filtrar sin exponer la entidad Categoria completa
 * ni arrastrar su relación inversa.
 */
public record ProductoPublicoDTO(
        UUID id,
        String nombre,
        String descripcion,
        String sku,
        String imagenUrl,
        TipoUnidad tipoUnidad,
        BigDecimal precioVenta,
        BigDecimal stockActual,
        boolean permiteCorte,
        CategoriaResumen categoria
) {

    /** Vista mínima de la categoría para el catálogo público. */
    public record CategoriaResumen(Long id, String nombre, String slug) {}

    /** Construye el DTO a partir de la entidad, copiando solo lo público. */
    public static ProductoPublicoDTO desde(Producto p) {
        var cat = p.getCategoria();
        CategoriaResumen catResumen = (cat != null)
                ? new CategoriaResumen(cat.getId(), cat.getNombre(), cat.getSlug())
                : null;

        return new ProductoPublicoDTO(
                p.getId(),
                p.getNombre(),
                p.getDescripcion(),
                p.getSku(),
                p.getImagenUrl(),
                p.getTipoUnidad(),
                p.getPrecioVenta(),
                p.getStockActual(),
                p.isPermiteCorte(),
                catResumen
        );
    }
}