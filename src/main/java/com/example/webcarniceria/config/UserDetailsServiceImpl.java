package com.example.webcarniceria.config;

import com.example.webcarniceria.domain.entities.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import com.example.webcarniceria.repositories.UsuarioRepository;

import java.util.List;

/**
 * Implementación de UserDetailsService que Spring Security llama
 * durante el proceso de autenticación (login) para cargar el usuario desde la BD.
 *
 * También es llamado por JwtAuthFilter en cada request autenticado
 * para verificar que el usuario sigue activo.
 *
 * El "username" en este sistema es el UUID del usuario, no el correo,
 * para no exponer datos personales en el token JWT.
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    /**
     * Carga el usuario por correo electrónico durante el login.
     * Spring Security llama este método con el valor del campo "username"
     * del formulario de login — en nuestro caso, el correo electrónico.
     *
     * @throws UsernameNotFoundException si el correo no existe o el usuario está inactivo
     */
    @Override
    public UserDetails loadUserByUsername(String correo)
            throws UsernameNotFoundException {

        Usuario usuario = usuarioRepository
                .findByCorreoElectronicoAndActivoTrue(correo)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Usuario no encontrado o inactivo: " + correo));

        // Convertir los roles de la entidad a GrantedAuthority de Spring Security
        List<SimpleGrantedAuthority> authorities = usuario.getRoles().stream()
                .map(rol -> new SimpleGrantedAuthority(rol.getNombre().name()))
                .toList();

        // El username del UserDetails es el UUID — será el subject del JWT
        // El password es el hash BCrypt almacenado — Spring Security lo compara
        return new User(
                usuario.getId().toString(),
                usuario.getContrasenaHash(),
                authorities);
    }
}