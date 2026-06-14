package com.example.webcarniceria.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuración central de seguridad del sistema.
 *
 * Decisiones de diseño:
 * - STATELESS: sin sesiones HTTP — cada request se autentica con el JWT
 * - CSRF deshabilitado: innecesario en APIs REST stateless con JWT
 * - BCrypt con fuerza 12: balance seguridad/rendimiento (2^12 iteraciones)
 * - CORS configurado para el origen del frontend React en desarrollo y producción
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity   // Habilita @PreAuthorize en los controllers
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsServiceImpl userDetailsService;

    @Value("${frontend.url:http://localhost:5173}")
    private String frontendUrl;

    /**
     * Cadena de filtros de seguridad.
     * Define qué endpoints son públicos y cuáles requieren autenticación.
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // Deshabilitar CSRF — no aplica a APIs REST stateless
                .csrf(AbstractHttpConfigurer::disable)

                // Configurar CORS con las reglas definidas en corsConfigurationSource()
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // Sin sesiones HTTP — JWT es stateless por diseño
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Reglas de autorización por endpoint
                .authorizeHttpRequests(auth -> auth

                        // ── Endpoints completamente públicos ────────────────────
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/catalogo/**").permitAll()
                        .requestMatchers("/api/pedidos/seguimiento/**").permitAll()
                        // Crear pedido es público: soporta guest checkout (clientes sin
                        // cuenta). El usuarioId queda null y los datos se leen del body.
                        // Si hay sesión, el JwtAuthFilter igual asocia el pedido al usuario.
                        .requestMatchers(HttpMethod.POST, "/api/pedidos").permitAll()

                        // ── Solo ADMIN ──────────────────────────────────────────
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        // ── ADMIN o REPARTIDOR ──────────────────────────────────
                        .requestMatchers(HttpMethod.PATCH, "/api/pedidos/*/estado")
                        .hasAnyRole("ADMIN", "REPARTIDOR")

                        // ── Cualquier usuario autenticado ───────────────────────
                        .anyRequest().authenticated())

                // Proveedor de autenticación con BCrypt y UserDetailsService
                .authenticationProvider(authenticationProvider())

                // Inyectar el filtro JWT antes del filtro estándar de Spring Security
                .addFilterBefore(jwtAuthFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Proveedor de autenticación que conecta UserDetailsService con BCrypt.
     * Spring Boot 4.x requiere pasar UserDetailsService en el constructor
     * en lugar de usar setters como en versiones anteriores.
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * BCryptPasswordEncoder con fuerza 12.
     * Fuerza 10 = ~100ms por hash (por defecto).
     * Fuerza 12 = ~400ms por hash — suficientemente lento para ataques de fuerza bruta
     * y suficientemente rápido para no degradar la experiencia de login.
     */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /**
     * AuthenticationManager expuesto como Bean para que AuthController
     * pueda invocar la autenticación programáticamente en el endpoint /login.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * Configuración CORS que permite requests del frontend React.
     * En producción, frontendUrl debe apuntar al dominio real del frontend.
     * Se configura en application.properties: frontend.url=https://carniceriasanchez.com
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration corsConfig = new CorsConfiguration();

        // Solo aceptar requests del frontend configurado
        corsConfig.setAllowedOrigins(List.of(frontendUrl));

        // Métodos HTTP permitidos para la API REST
        corsConfig.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // Headers permitidos incluyendo Authorization para el JWT y
        // Idempotency-Key para la creación idempotente de pedidos (evita
        // pedidos duplicados por doble clic o reintentos de red). Sin este
        // header en la lista, el navegador bloquea por CORS toda petición de
        // checkout que lo incluya.
        corsConfig.setAllowedHeaders(
                List.of("Authorization", "Content-Type", "Accept", "Idempotency-Key"));

        // Permitir que el frontend lea el header Authorization en las respuestas
        corsConfig.setExposedHeaders(List.of("Authorization"));

        // Permitir cookies (necesario si en el futuro se usan httpOnly cookies)
        corsConfig.setAllowCredentials(true);

        // Cachear la respuesta del preflight OPTIONS por 1 hora
        corsConfig.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", corsConfig);
        return source;
    }
}