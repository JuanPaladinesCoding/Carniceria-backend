package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Merma;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Acceso a datos del registro de mermas de inventario.
 */
@Repository
public interface MermaRepository extends JpaRepository<Merma, Long> {

    /** Historial de mermas de un producto específico para auditoría. */
    Page<Merma> findByProductoIdOrderByFechaDesc(UUID productoId, Pageable pageable);

    /** Mermas en un rango de fechas para reportes del admin. */
    @Query("SELECT m FROM Merma m WHERE m.fecha BETWEEN :inicio AND :fin " +
            "ORDER BY m.fecha DESC")
    List<Merma> findEntreFechas(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin);

    /** Total de pérdida económica por mermas en un período.
     *  Multiplica cantidadPerdida × precioCosto del producto para valorizar la merma. */
    @Query("SELECT COALESCE(SUM(m.cantidadPerdida * p.precioCosto), 0) " +
            "FROM Merma m JOIN m.producto p " +
            "WHERE m.fecha BETWEEN :inicio AND :fin")
    BigDecimal calcularPerdidaEconomica(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin);
}