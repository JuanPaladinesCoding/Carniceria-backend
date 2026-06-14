package com.example.webcarniceria.domain.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Representa una categoría de productos en el catálogo (ej: Res, Cerdo, Pollo, Embutidos).
 * Es la raíz del árbol de catálogo — Producto depende de esta entidad mediante FK.
 *
 * Decisión de diseño: se usa Long como PK aquí (no UUID) porque las categorías
 * son un catálogo pequeño, estático y gestionado solo por ADMIN. No requieren
 * el nivel de oscurecimiento ni distribución que justifica UUID.
 *
 * NOTA: Se usa @Getter/@Setter en lugar de @Data para evitar que Lombok genere
 * equals/hashCode que itera la colección 'productos' durante la serialización JSON,
 * causando un bucle infinito (circular reference, nesting depth 501).
 */
@Entity
@Table(name = "categorias")
@Getter
@Setter
@NoArgsConstructor
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Nombre visible de la categoría en la interfaz del cliente.
     * Ej: "Res", "Cerdo", "Pollo", "Embutidos y Fiambres".
     */
    @NotBlank(message = "El nombre de la categoría no puede estar vacío")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    /**
     * Descripción opcional para mostrar al cliente en la página de la categoría.
     */
    @Size(max = 500, message = "La descripción no puede superar los 500 caracteres")
    @Column(name = "descripcion", length = 500)
    private String descripcion;

    /**
     * Slug URL-friendly generado a partir del nombre para construir rutas limpias.
     * Ej: "res", "cerdo", "embutidos-y-fiambres".
     * Debe ser único para evitar colisiones de rutas en el frontend.
     * La generación del slug es responsabilidad del servicio, no de la entidad.
     */
    @NotBlank(message = "El slug no puede estar vacío")
    @Size(max = 120, message = "El slug no puede superar los 120 caracteres")
    @Column(name = "slug", nullable = false, unique = true, length = 120)
    private String slug;

    /**
     * Borrado lógico: false = categoría desactivada, no aparece en el catálogo público.
     * Nunca se ejecuta DELETE físico para preservar la integridad referencial
     * con los productos históricos asociados a esta categoría.
     */
    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    /**
     * Relación inversa: lista de productos que pertenecen a esta categoría.
     * LAZY loading obligatorio — nunca se necesita la lista completa al consultar
     * una categoría; se carga bajo demanda desde el servicio cuando se requiera.
     * mappedBy apunta al campo 'categoria' en la entidad Producto.
     *
     * @JsonIgnore rompe la referencia circular Categoria → Producto → Categoria → ...
     * que causaba nesting depth 501 al serializar a JSON.
     */
    @JsonIgnore
    @OneToMany(mappedBy = "categoria", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<Producto> productos = new ArrayList<>();
}