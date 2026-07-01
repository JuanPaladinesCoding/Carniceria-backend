package com.example.webcarniceria.domain.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.example.webcarniceria.domain.enums.TipoIdentificacion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Representa a cualquier actor del sistema: cliente, administrador o repartidor.
 *
 * IMPORTANTE: Se usa @Getter/@Setter en lugar de @Data para evitar ConcurrentModificationException
 * en Hibernate 7.x con relaciones ManyToMany bidireccionales. @Data genera equals/hashCode
 * que iteran sobre la colección 'roles' durante su inicialización por Hibernate.
 */
@Entity
@Table(name = "usuarios", indexes = {
        @Index(name = "idx_usuario_correo", columnList = "correo_electronico", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false, columnDefinition = "UUID")
    private UUID id;

    @NotBlank(message = "El nombre no puede estar vacío")
    @Size(max = 100)
    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @NotBlank(message = "El apellido no puede estar vacío")
    @Size(max = 100)
    @Column(name = "apellido", nullable = false, length = 100)
    private String apellido;

    @NotBlank(message = "El correo no puede estar vacío")
    @Email(message = "El formato del correo electrónico no es válido")
    @Size(max = 180)
    @Column(name = "correo_electronico", nullable = false, unique = true, length = 180)
    private String correoElectronico;

    /**
     * Tipo de identificación del cliente (para facturación).
     * Nullable: los usuarios registrados antes de esta funcionalidad no lo tienen.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_identificacion", length = 20)
    private TipoIdentificacion tipoIdentificacion;

    /**
     * Número de identificación (cédula/RUC/pasaporte) para facturación.
     * Nullable por compatibilidad con usuarios existentes. Se captura en el registro.
     */
    @Size(max = 20)
    @Column(name = "numero_identificacion", length = 20)
    private String numeroIdentificacion;
    @NotBlank(message = "La contraseña no puede estar vacía")
    @Column(name = "contrasena_hash", nullable = false, length = 60)
    private String contrasenaHash;

    @Size(max = 20)
    @Column(name = "telefono", length = 20)
    private String telefono;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "saldo_cashback", nullable = false, precision = 10, scale = 2)
    private BigDecimal saldoCashback = BigDecimal.ZERO;

    /**
     * Versión para bloqueo optimista (optimistic locking). Hibernate la
     * incrementa en cada UPDATE y verifica que no haya cambiado entremedio.
     * Si dos transacciones modifican el mismo usuario a la vez (p.ej. dos
     * pedidos simultáneos redimiendo cashback), una de ellas detecta la
     * versión cambiada y falla con OptimisticLockException en vez de pisar
     * el cambio de la otra. Es una segunda capa de defensa que complementa
     * el débito atómico de cashback (debitarCashbackSiHay) del repositorio.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    /**
     * FetchType.EAGER justificado: Spring Security necesita los roles en cada
     * validación de JWT. Se usa LinkedHashSet para orden consistente y evitar
     * problemas de concurrencia durante la inicialización de Hibernate.
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "usuario_roles",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "rol_id")
    )
    private Set<Rol> roles = new HashSet<>();

    @PrePersist
    protected void antesDeInsertar() {
        this.fechaCreacion = LocalDateTime.now();
    }
}