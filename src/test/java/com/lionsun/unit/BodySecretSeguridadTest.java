package com.lionsun.unit;

import com.lionsun.configuracion.*;
import com.lionsun.identidad.dto.EstadoAutenticacion;
import com.lionsun.identidad.entity.*;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.operaciones.controller.BodySecretController;
import com.lionsun.operaciones.exception.BodySecretNoDisponible;
import com.lionsun.operaciones.repository.*;
import com.lionsun.operaciones.service.BodySecretService;
import com.lionsun.operaciones.service.impl.BodySecretServiceImpl;
import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/** Cadena HTTP y proxy de método reales, sin DataSource ni SQL. */
class BodySecretSeguridadTest {
    @Configuration @EnableWebMvc @EnableWebSecurity
    @Import({ConfiguracionSeguridad.class,BodySecretController.class})
    static class Config {
        @Bean UsuarioRepository usuarios() { return mock(UsuarioRepository.class); }
        @Bean BodySecretRepository identidades() { return mock(BodySecretRepository.class); }
        @Bean ReporteDeudoresRepository deudores() { return mock(ReporteDeudoresRepository.class); }
        @Bean PlatformTransactionManager tx() { return mock(PlatformTransactionManager.class); }
        @Bean BodySecretService servicio(BodySecretRepository i, ReporteDeudoresRepository d, PlatformTransactionManager t) {
            return new BodySecretServiceImpl(new ConfiguracionBodySecret("false",""),i,d,t,Clock.systemUTC());
        }
    }
    private AnnotationConfigWebApplicationContext contexto;
    private MockMvc mvc;
    @BeforeEach void iniciar() {
        contexto = new AnnotationConfigWebApplicationContext(); contexto.setServletContext(new MockServletContext());
        contexto.register(Config.class); contexto.refresh();
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }
    @AfterEach void cerrar() { SecurityContextHolder.clearContext(); contexto.close(); }
    private UsuarioAutenticado actor(RolUsuario rol) {
        var u = Usuario.builder().id(7).username("fixture").nombre("Ensayo").rol(rol).activo(true).passwordHash("no-utilizado").build();
        when(contexto.getBean(UsuarioRepository.class).findEstadoAutenticacionByUsername("fixture")).thenReturn(Optional.of(new EstadoAutenticacion() {
            public Integer getId() { return 7; } public Boolean getActivo() { return true; } public RolUsuario getRol() { return rol; }
        }));
        return new UsuarioAutenticado(u);
    }
    @Test void anonimoDenegado() throws Exception { mvc.perform(get("/api/admin/reportes/body-secret")).andExpect(status().isUnauthorized()); }
    @Test void rolesNoAdministrativosDenegadosEnHttpYServicio() throws Exception {
        for(var rol:new RolUsuario[]{RolUsuario.LECTOR,RolUsuario.VENDEDOR}) {
            var actor = actor(rol);
            mvc.perform(get("/api/admin/reportes/body-secret").with(user(actor))).andExpect(status().isForbidden());
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,actor.getAuthorities()));
            assertThrows(AccessDeniedException.class,()->contexto.getBean(BodySecretService.class).consultar());
            SecurityContextHolder.clearContext();
        }
        verifyNoInteractions(contexto.getBean(BodySecretRepository.class),contexto.getBean(ReporteDeudoresRepository.class),contexto.getBean(PlatformTransactionManager.class));
    }
    @Test void administradorRecibeEstadoExplicitoSinDeudaFicticia() throws Exception {
        var actor = actor(RolUsuario.ADMINISTRADOR);
        mvc.perform(get("/api/admin/reportes/body-secret").with(user(actor))).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("BODY_SECRET_NO_HABILITADO")).andExpect(jsonPath("$.deudaTotal").doesNotExist());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,actor.getAuthorities()));
        assertThrows(BodySecretNoDisponible.class,()->contexto.getBean(BodySecretService.class).consultar());
    }
    @Test void endpointNoAceptaEscrituraInclusoParaAdministrador() throws Exception {
        mvc.perform(post("/api/admin/reportes/body-secret").with(user(actor(RolUsuario.ADMINISTRADOR)))
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(contexto.getBean(BodySecretRepository.class),contexto.getBean(ReporteDeudoresRepository.class),contexto.getBean(PlatformTransactionManager.class));
    }
}
