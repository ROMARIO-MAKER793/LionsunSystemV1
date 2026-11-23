package com.lionsun.configuracion;

import com.lionsun.identidad.repository.UsuarioRepository;
import java.util.Locale;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class ConfiguracionSeguridad {
    // El encoder también es necesario para el bootstrap sin servidor web.
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    UserDetailsService userDetailsService(UsuarioRepository repository) {
        return username -> repository.findByUsername(username.toLowerCase(Locale.ROOT))
                .map(user -> User.withUsername(user.getUsername()).password(user.getPasswordHash())
                        .roles(user.getRol().name()).disabled(!Boolean.TRUE.equals(user.getActivo())).build())
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"));
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain identityFilterChain(HttpSecurity http) throws Exception {
        return http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.csrfTokenRepository(new CookieCsrfTokenRepository()))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/auth/me", "/api/auth/csrf").authenticated()
                        // Lista de consultas comerciales; no concede gestión administrativa.
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/clientes", "/api/clientes/*", "/api/clientes/deudores",
                                "/api/clientes/*/guias", "/api/clientes/*/estado-cuenta",
                                "/api/clientes/*/cobranzas", "/api/cobranzas/*",
                                "/api/clientes/*/credito", "/api/clientes/*/credito/movimientos",
                                "/api/guias", "/api/guias/*")
                            .hasAnyRole("VENDEDOR", "ADMINISTRADOR", "LECTOR")
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/admin/reportes/resumen", "/api/admin/reportes/ventas",
                                "/api/admin/reportes/ventas/agrupaciones", "/api/admin/reportes/cobranzas",
                                "/api/admin/reportes/cobranzas/agrupaciones", "/api/admin/reportes/deudores",
                                "/api/admin/reportes/deudores/*/guias", "/api/admin/clientes/*/movimientos-guias")
                            .hasAnyRole("ADMINISTRADOR", "LECTOR")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/guias", "/api/cobranzas").hasAnyRole("VENDEDOR", "ADMINISTRADOR")
                        .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/guias/*", "/api/guias/*/importe").hasAnyRole("VENDEDOR", "ADMINISTRADOR")
                        .requestMatchers("/api/clientes", "/api/clientes/**").hasAnyRole("VENDEDOR", "ADMINISTRADOR")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/admin/pagos/*/reversion").hasRole("ADMINISTRADOR")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/admin/guias/*/anulacion").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/admin/usuarios", "/api/admin/usuarios/**").hasRole("ADMINISTRADOR")
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .formLogin(form -> form.disable()).logout(logout -> logout.disable()).build();
    }
}
