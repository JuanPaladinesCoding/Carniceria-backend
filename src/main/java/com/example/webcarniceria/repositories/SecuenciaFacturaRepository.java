package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.SecuenciaFactura;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SecuenciaFacturaRepository extends JpaRepository<SecuenciaFactura, Integer> {

    /**
     * Incrementa el contador en 1 de forma atómica (un solo UPDATE en la BD).
     * La base de datos serializa los UPDATE concurrentes sobre la misma fila,
     * así que dos llamadas simultáneas producen incrementos distintos.
     */
    @Modifying
    @Query("UPDATE SecuenciaFactura s SET s.ultimoNumero = s.ultimoNumero + 1 WHERE s.id = 1")
    void incrementar();

    /**
     * Lee el valor actual del contador BLOQUEANDO la fila (PESSIMISTIC_WRITE).
     * Combinado con incrementar() dentro de la misma transacción, garantiza
     * que cada factura obtenga un número único sin condiciones de carrera.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SecuenciaFactura s WHERE s.id = 1")
    SecuenciaFactura obtenerConBloqueo();
}