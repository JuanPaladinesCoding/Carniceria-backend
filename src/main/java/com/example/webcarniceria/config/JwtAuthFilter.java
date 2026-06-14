package com.example.webcarniceria.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filtro JWT que se ejecuta UNA VEZ por cada request HTTP.
 *
 * Flujo de validación:
 * 1. Extraer el token del header "Authorization: Bearer <token>"
 * 2. Validar firma y expiración del token con JwtUtil
 * 3. Extraer usuarioId y rol del token (sin consultar la BD)
 * 4. Inyectar la autenticación en el SecurityContext para que
 *    @PreAuthorize y hasRole() funcionen en los controllers
 *
 * Si el token es inválido o ausente, el filtro simplemente no inyecta
 * la autenticación y deja que Spring Security rechace el request
 * si el endpoint lo requiere. No lanza excepciones aquí.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String token = extraerToken(request);

        // Si hay token y es válido, inyectar autenticación en el contexto
        if (token != null && jwtUtil.esValido(token)) {
            String usuarioId = jwtUtil.extraerUsuarioId(token);
            String rol = jwtUtil.extraerRol(token);

            // Construir autenticación con el rol extraído del token
            // Evitamos consultar la BD en cada request — el rol ya viene en el JWT
            List<SimpleGrantedAuthority> authorities =
                    List.of(new SimpleGrantedAuthority(rol));

            UsernamePasswordAuthenticationToken autenticacion =
                    new UsernamePasswordAuthenticationToken(
                            usuarioId, null, authorities);

            autenticacion.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request));

            // Exponer el usuarioId como atributo para que los controllers lo lean
            request.setAttribute("usuarioId",
                    java.util.UUID.fromString(usuarioId));

            SecurityContextHolder.getContext().setAuthentication(autenticacion);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Extrae el token del header Authorization eliminando el prefijo "Bearer ".
     * Retorna null si el header está ausente o tiene formato incorrecto.
     */
    private String extraerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}