package com.example.webcarniceria.domain.entities;

import jakarta.persistence.*;

/**
 * Contador persistente para la numeración secuencial de facturas (formato SRI).
 *
 * Existe una sola fila (id = 1) que guarda el último número emitido. El
 * incremento se hace de forma atómica a nivel de base de datos
 * (ver FacturaSecuenciaRepository.incrementarYObtener), de modo que dos
 * facturas generadas simultáneamente nunca reciben el mismo número, y un
 * número ya emitido nunca se reutiliza aunque una factura se anule.
 *
 * Esto reemplaza el frágil count()+1, que podía colisionar o repetir números.
 */
@Entity
@Table(name = "secuencia_factura")
public class SecuenciaFactura {

    @Id
    @Column(name = "id")
    private Integer id;

    /** Último número secuencial emitido. El siguiente será este + 1. */
    @Column(name = "ultimo_numero", nullable = false)
    private Long ultimoNumero;

    protected SecuenciaFactura() {}

    public Integer getId() { return id; }
    public Long getUltimoNumero() { return ultimoNumero; }
}