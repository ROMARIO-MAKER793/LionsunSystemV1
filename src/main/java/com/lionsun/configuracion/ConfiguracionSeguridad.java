package com.lionsun.configuracion;

import com.lionsun.identidad.repository.UsuarioRepository;
import java.util.Locale;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.context.SecurityContextHolderFilter;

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
                .map(UsuarioAutenticado::new)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"));
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain identityFilterChain(HttpSecurity http, UsuarioRepository usuarios,
            @Value("${server.servlet.session.cookie.secure:true}") boolean cookieSegura) throws Exception {
        var tokens = new CookieCsrfTokenRepository();
        tokens.setCookieCustomizer(cookie -> cookie.httpOnly(true).secure(cookieSegura).sameSite("Lax"));
        return http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId()))
                .requestCache(cache -> cache.disable())
                .csrf(csrf -> csrf.csrfTokenRepository(tokens))
                .addFilterAfter(new FiltroEstadoSesion(usuarios), SecurityContextHolderFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) -> RespuestasSeguridad.noAutenticado(response))
                        .accessDeniedHandler((request, response, error) -> {
                            boolean csrf = error instanceof CsrfException;
                            RespuestasSeguridad.escribir(response, 403,
                                    csrf ? "CSRF_INVALIDO" : "ACCESO_DENEGADO",
                                    csrf ? "Actualiza la protección de la sesión e inténtalo nuevamente."
                                         : "No tienes permiso para realizar esta acción.");
                        }))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Solo shell y recursos públicos; las reglas de /api permanecen debajo.
                        .requestMatchers(ControladorFrontend::esRutaPublica).permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/api/auth/me").authenticated()
                        // Lista de consultas comerciales; no concede gestión administrativa.
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/admin/reportes/body-secret").hasAnyRole("ADMINISTRADOR", "LECTOR")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/admin/reportes/cobranzas/exportacion").hasRole("ADMINISTRADOR")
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
                        .requestMatchers("/api/admin/guias/apertura-historica").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/admin/usuarios", "/api/admin/usuarios/**").hasRole("ADMINISTRADOR")
                        .anyRequest().denyAll())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.loginPage("/api/auth/login").loginProcessingUrl("/api/auth/login")
                        .successHandler((request, response, auth) -> response.setStatus(204))
                        .failureHandler((request, response, error) -> {
                            new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler()
                                    .logout(request, response, null);
                            RespuestasSeguridad.noAutenticado(response);
                        }))
                .logout(logout -> logout.logoutUrl("/api/auth/logout").invalidateHttpSession(true)
                        .clearAuthentication(true).deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .build();
    }
}
