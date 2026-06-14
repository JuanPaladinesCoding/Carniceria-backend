package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Acceso a datos de categorías del catálogo.
 */
@Repository
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    /** Catálogo público: solo categorías activas con al menos un producto activo. */
    @Query("SELECT DISTINCT c FROM Categoria c JOIN c.productos p " +
            "WHERE c.activo = true AND p.activo = true " +
            "ORDER BY c.nombre ASC")
    List<Categoria> findAllActivasConProductos();

    /** Todas las categorías activas para el panel admin (incluyendo las sin productos). */
    List<Categoria> findByActivoTrueOrderByNombreAsc();

    /** Búsqueda por slug para resolver rutas del frontend (/catalogo/res). */
    Optional<Categoria> findBySlugAndActivoTrue(String slug);

    /** Validación de unicidad del slug antes de crear o actualizar. */
    boolean existsBySlugAndIdNot(String slug, Long id);

    /** Validación de unicidad del nombre (evita duplicados como "Res" y "Res "). */
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}