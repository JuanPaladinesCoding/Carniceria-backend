package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.CashbackTransaccion;
import com.example.webcarniceria.domain.enums.TipoCashback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Acceso al libro contable de cashback.
 * Permite reconstruir el historial completo de un cliente
 * y verificar la integridad del saldo acumulado.
 */
@Repository
public interface CashbackTransaccionRepository extends JpaRepository<CashbackTransaccion, Long> {

    /** Historial de cashback del cliente para la vista "Mi wallet" en el frontend. */
    Page<CashbackTransaccion> findByUsuarioIdOrderByFechaDesc(UUID usuarioId, Pageable pageable);

    /** Verificación de integridad: recalcula el saldo desde el historial.
     *  GANADO y AJUSTE_ADMIN positivo suman; REDIMIDO resta.
     *  Si difiere de Usuario.saldoCashback indica inconsistencia de datos. */
    @Query("SELECT COALESCE(SUM(CASE WHEN t.tipo = 'GANADO' THEN t.monto " +
            "WHEN t.tipo = 'REDIMIDO' THEN -t.monto " +
            "ELSE t.monto END), 0) " +
            "FROM CashbackTransaccion t WHERE t.usuario.id = :usuarioId")
    BigDecimal calcularSaldoDesdeHistorial(@Param("usuarioId") UUID usuarioId);

    /** Total de cashback emitido (GANADO) en un período para el resumen del admin. */
    @Query("SELECT COALESCE(SUM(t.monto), 0) FROM CashbackTransaccion t " +
            "WHERE t.tipo = :tipo AND t.fecha >= :inicio AND t.fecha < :fin")
    BigDecimal sumarPorTipoEnPeriodo(
            @Param("tipo") TipoCashback tipo,
            @Param("inicio") java.time.LocalDateTime inicio,
            @Param("fin") java.time.LocalDateTime fin);
}