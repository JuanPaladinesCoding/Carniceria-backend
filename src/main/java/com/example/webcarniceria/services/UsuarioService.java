package com.example.webcarniceria.services;

import com.example.webcarniceria.domain.dto.ClienteDTO;
import com.example.webcarniceria.domain.entities.Rol;
import com.example.webcarniceria.domain.entities.Usuario;
import com.example.webcarniceria.domain.enums.NombreRol;
import com.example.webcarniceria.domain.enums.TipoIdentificacion;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.webcarniceria.repositories.RolRepository;
import com.example.webcarniceria.repositories.UsuarioRepository;

import java.util.Set;
import java.util.UUID;

/**
 * Gestiona el ciclo de vida de los usuarios: registro, consulta y desactivación.
 * La autenticación en sí (login + generación de JWT) es responsabilidad de
 * Spring Security + JwtFilter — este servicio solo gestiona los datos del usuario.
 */
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    /**
     * Registra un nuevo cliente en el sistema.
     * Valida unicidad del correo, hashea la contraseña y asigna ROLE_CUSTOMER.
     *
     * @throws IllegalArgumentException si el correo ya está registrado
     */
    @Transactional
    public Usuario registrarCliente(String nombre, String apellido,
                                    String correo, String contrasenaPlana,
                                    String telefono, String numeroIdentificacion) {

        if (usuarioRepository.existsByCorreoElectronico(correo)) {
            throw new IllegalArgumentException(
                    "El correo electrónico ya está registrado: " + correo);
        }

        Rol rolCliente = rolRepository.findByNombre(NombreRol.ROLE_CUSTOMER)
                .orElseThrow(() -> new IllegalStateException(
                        "Rol ROLE_CUSTOMER no encontrado. Ejecuta el seeder inicial."));

        Usuario nuevoUsuario = new Usuario();
        nuevoUsuario.setNombre(nombre);
        nuevoUsuario.setApellido(apellido);
        nuevoUsuario.setCorreoElectronico(correo);
        nuevoUsuario.setTelefono(telefono);
        nuevoUsuario.setContrasenaHash(passwordEncoder.encode(contrasenaPlana));
        nuevoUsuario.setRoles(Set.of(rolCliente));
        // Identificación para facturación (en el registro asumimos cédula)
        if (numeroIdentificacion != null && !numeroIdentificacion.isBlank()) {
            nuevoUsuario.setNumeroIdentificacion(numeroIdentificacion.trim());
            nuevoUsuario.setTipoIdentificacion(TipoIdentificacion.CEDULA);
        }

        return usuarioRepository.save(nuevoUsuario);
    }

    /**
     * Lista los clientes (ROLE_CUSTOMER) para el panel de administración,
     * con paginación y búsqueda opcional por nombre o correo.
     *
     * Devuelve un Page de ClienteDTO (no de la entidad Usuario). La conversión
     * a DTO ocurre AQUÍ, dentro de la transacción (sesión de Hibernate abierta),
     * de modo que:
     *   - No se produce LazyInitializationException al serializar 'roles'.
     *   - No se filtra el contrasenaHash al frontend.
     *   - Se rompe la referencia circular Usuario <-> Rol.
     */
    @Transactional(readOnly = true)
    public Page<ClienteDTO> listarClientes(String busqueda, Pageable pageable) {
        String filtro = (busqueda == null || busqueda.isBlank()) ? null : busqueda;
        return usuarioRepository.findClientes(filtro, pageable)
                .map(ClienteDTO::desde);
    }

    /**
     * Consulta el perfil de un usuario por su ID.
     *
     * @throws IllegalArgumentException si el usuario no existe o está inactivo
     */
    @Transactional(readOnly = true)
    public Usuario obtenerPorId(UUID id) {
        return usuarioRepository.findById(id)
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuario no encontrado con ID: " + id));
    }

    /**
     * Desactiva un usuario (borrado lógico).
     * No elimina el registro para preservar el historial de pedidos asociado.
     *
     * @throws IllegalArgumentException si el usuario no existe
     */
    @Transactional
    public void desactivarUsuario(UUID id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuario no encontrado con ID: " + id));
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    /**
     * Actualiza datos básicos del perfil. El correo y la contraseña
     * tienen sus propios métodos por implicar validaciones adicionales.
     */
    @Transactional
    public Usuario actualizarPerfil(UUID id, String nombre,
                                    String apellido, String telefono) {
        Usuario usuario = obtenerPorId(id);
        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setTelefono(telefono);
        return usuarioRepository.save(usuario);
    }

    /**
     * Cambia la contraseña validando que la actual sea correcta.
     *
     * @throws IllegalArgumentException si la contraseña actual no coincide
     */
    @Transactional
    public void cambiarContrasena(UUID id, String contrasenaActual,
                                  String contrasenaNueva) {
        Usuario usuario = obtenerPorId(id);

        // Verificar que la contraseña actual sea correcta antes de cambiarla
        if (!passwordEncoder.matches(contrasenaActual, usuario.getContrasenaHash())) {
            throw new IllegalArgumentException("La contraseña actual es incorrecta.");
        }

        usuario.setContrasenaHash(passwordEncoder.encode(contrasenaNueva));
        usuarioRepository.save(usuario);
    }
}