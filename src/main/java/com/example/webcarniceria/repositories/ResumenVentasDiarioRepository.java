package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.ResumenVentasDiario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la caché de resúmenes diarios de ventas.
 * Las queries de rango son el núcleo del dashboard de estadísticas:
 * semanal, mensual, trimestral, semestral — todas usan BETWEEN sobre el índice de fecha.
 */
@Repository
public interface ResumenVentasDiarioRepository extends JpaRepository<ResumenVentasDiario, Long> {

    /** Lookup del día actual para actualizar o crear el resumen al entregar un pedido. */
    Optional<ResumenVentasDiario> findByFecha(LocalDate fecha);

    /** Resúmenes en un rango de fechas — base de todas las vistas del dashboard.
     *  El frontend o el servicio calcula semanal/mensual/trimestral/semestral
     *  usando esta misma query con distintos rangos de fecha. */
    List<ResumenVentasDiario> findByFechaBetweenOrderByFechaAsc(
            LocalDate inicio, LocalDate fin);

    /** Totales agregados para el período seleccionado — evita sumar en Java.
     *  Devuelve un Object[] con: [totalIngresos, totalCosto, gananciaBruta,
     *  cashbackEmitido, cashbackRedimido, totalPedidos, totalCancelados]. */
    @Query("SELECT SUM(r.totalIngresos), SUM(r.totalCosto), SUM(r.gananciaBruta), " +
            "SUM(r.cashbackEmitido), SUM(r.cashbackRedimido), " +
            "SUM(r.totalPedidosEntregados), SUM(r.totalPedidosCancelados) " +
            "FROM ResumenVentasDiario r WHERE r.fecha BETWEEN :inicio AND :fin")
    Object[] calcularTotalesPeriodo(
            @Param("inicio") LocalDate inicio,
            @Param("fin") LocalDate fin);
}