package com.example.webcarniceria.domain.entities;

import com.example.webcarniceria.domain.enums.NombreRol;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

/**
 * Entidad de roles de seguridad del sistema.
 *
 * IMPORTANTE: Se usa @Getter/@Setter en lugar de @Data para evitar que Lombok
 * genere equals/hashCode que iteren sobre colecciones durante la carga de Hibernate.
 * Con @Data en entidades ManyToMany bidireccionales, Hibernate 7.x lanza
 * ConcurrentModificationException al inicializar el PersistentSet.
 */
@Entity
@Table(name = "roles")
@Getter
@Setter
@NoArgsConstructor
public class Rol {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "nombre", nullable = false, unique = true, length = 30)
    private NombreRol nombre;

    @ManyToMany(mappedBy = "roles", fetch = FetchType.LAZY)
    private Set<Usuario> usuarios = new HashSet<>();
}