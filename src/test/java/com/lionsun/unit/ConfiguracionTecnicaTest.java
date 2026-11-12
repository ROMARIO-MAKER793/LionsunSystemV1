package com.lionsun.unit;

import com.lionsun.configuracion.ConfiguracionReloj;
import com.lionsun.configuracion.ConfiguracionSeguridad;
import com.lionsun.configuracion.ConfiguracionErroresValidacion;
import java.time.Clock;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import static org.junit.jupiter.api.Assertions.*;

class ConfiguracionTecnicaTest {
    @Test
    void contextoNoWebConservaEncoderBootstrapYRelojUtcSinInfraestructuraHttp() {
        try (var context = new AnnotationConfigApplicationContext(
                ConfiguracionSeguridad.class, ConfiguracionReloj.class, ConfiguracionErroresValidacion.class)) {
            var encoder = context.getBean(PasswordEncoder.class);
            String hash = encoder.encode("ContrasenaDePrueba123");
            assertTrue(hash.startsWith("$2a$12$"));
            assertTrue(encoder.matches("ContrasenaDePrueba123", hash));
            assertEquals(ZoneOffset.UTC, context.getBean(Clock.class).getZone());
            assertTrue(context.getBeansOfType(SecurityFilterChain.class).isEmpty());
            assertTrue(context.getBeansOfType(UserDetailsService.class).isEmpty());
            assertTrue(context.getBeansOfType(ConfiguracionErroresValidacion.class).isEmpty());
            // Method security ya importa AuthorizationProxyWebConfiguration en el contexto previo.
            try (var baseline = new AnnotationConfigApplicationContext(
                    ConfiguracionSeguridad.class, ConfiguracionReloj.class)) {
                assertEquals(baseline.getBeansOfType(org.springframework.web.servlet.config.annotation.WebMvcConfigurer.class).keySet(),
                        context.getBeansOfType(org.springframework.web.servlet.config.annotation.WebMvcConfigurer.class).keySet());
            }
        }
    }

    @Test
    void seguridadPorMetodosSigueAplicandoseEnUnContextoNoWeb() {
        try (var context = new AnnotationConfigApplicationContext(
                ConfiguracionSeguridad.class, AccionAdministrativa.class)) {
            var action = context.getBean(AccionAdministrativa.class);
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    "vendedor", "unused", AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
            assertThrows(AccessDeniedException.class, action::ejecutar);
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    "administrador", "unused", AuthorityUtils.createAuthorityList("ROLE_ADMINISTRADOR")));
            assertEquals("permitido", action.ejecutar());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    public static class AccionAdministrativa {
        @PreAuthorize("hasRole('ADMINISTRADOR')")
        public String ejecutar() { return "permitido"; }
    }
}
