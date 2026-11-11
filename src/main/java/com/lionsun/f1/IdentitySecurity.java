package com.lionsun.f1;

import com.lionsun.repository.UsuarioRepository;
import java.util.Locale;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class IdentitySecurity {
    @Bean
    UserDetailsService userDetailsService(UsuarioRepository repository) {
        return username -> repository.findByUsername(username.toLowerCase(Locale.ROOT))
                .map(user -> User.withUsername(user.getUsername()).password(user.getPasswordHash())
                        .roles(user.getRol().name()).disabled(!Boolean.TRUE.equals(user.getActivo())).build())
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"));
    }
    @Bean
    SecurityFilterChain identityFilterChain(HttpSecurity http) throws Exception {
        return http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.csrfTokenRepository(new CookieCsrfTokenRepository()))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/auth/me", "/api/auth/csrf").authenticated()
                        .requestMatchers("/api/clientes", "/api/clientes/**").hasAnyRole("VENDEDOR", "ADMINISTRADOR")
                        .requestMatchers("/api/admin/usuarios", "/api/admin/usuarios/**").hasRole("ADMINISTRADOR")
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .formLogin(form -> form.disable()).logout(logout -> logout.disable()).build();
    }
}
