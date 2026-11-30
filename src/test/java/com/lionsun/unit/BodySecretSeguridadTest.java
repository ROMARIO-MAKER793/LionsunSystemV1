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
import java.util.List;
import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
        @Bean ConfiguracionBodySecret configuracion() {
            var c = mock(ConfiguracionBodySecret.class);
            when(c.miembrosValidados()).thenThrow(BodySecretNoDisponible.deshabilitado());
            return c;
        }
        @Bean BodySecretService servicio(ConfiguracionBodySecret c, BodySecretRepository i, ReporteDeudoresRepository d, PlatformTransactionManager t) {
            return new BodySecretServiceImpl(c,i,d,t,Clock.systemUTC());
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
        for(var rol:new RolUsuario[]{RolUsuario.VENDEDOR}) {
            var actor = actor(rol);
            mvc.perform(get("/api/admin/reportes/body-secret").with(user(actor))).andExpect(status().isForbidden());
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,actor.getAuthorities()));
            assertThrows(AccessDeniedException.class,()->contexto.getBean(BodySecretService.class).consultar());
            SecurityContextHolder.clearContext();
        }
        verifyNoInteractions(contexto.getBean(BodySecretRepository.class),contexto.getBean(ReporteDeudoresRepository.class),contexto.getBean(PlatformTransactionManager.class));
    }
    @ParameterizedTest @EnumSource(value=RolUsuario.class,names={"ADMINISTRADOR","LECTOR"})
    void rolAutorizadoRecibeEstadoExplicitoSinDeudaFicticia(RolUsuario rol) throws Exception {
        var actor = actor(rol);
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
    @ParameterizedTest @EnumSource(value=RolUsuario.class,names={"ADMINISTRADOR","LECTOR"})
    void consultaHttpYServicioConservanDeudaCreditoYLectura(RolUsuario rol) throws Exception {
        var miembros = new ConfiguracionBodySecret("true",BodySecretTest.MIEMBROS).miembrosValidados();
        doReturn(miembros).when(contexto.getBean(ConfiguracionBodySecret.class)).miembrosValidados();
        var identidades = contexto.getBean(BodySecretRepository.class);
        when(identidades.identidades(anyList())).thenReturn(miembros.stream().map(m->new BodySecretRepository.Identidad(m.clienteId(),"Empresa ficticia",m.documento())).toList());
        var deudores = contexto.getBean(ReporteDeudoresRepository.class);
        var cero = new BigDecimal("0.00"); var deuda = new BigDecimal("12.34"); var credito = new BigDecimal("5.00");
        when(deudores.totales(anyInt(),any())).thenReturn(new ReporteDeudoresRepository.Resultado(0,
                new com.lionsun.operaciones.dto.ReporteDeudoresResponse.Totales(1,deuda,1,cero,List.of())));
        when(deudores.cliente(anyInt(),any())).thenAnswer(i->Optional.of(new com.lionsun.operaciones.dto.ReporteDeudoresResponse.ClienteDeudor(
                i.getArgument(0),"Empresa ficticia",true,deuda,1,credito,null,null,List.of(),null)));
        var tx = contexto.getBean(PlatformTransactionManager.class);
        when(tx.getTransaction(any())).thenReturn(mock(org.springframework.transaction.TransactionStatus.class));
        var actor = actor(rol);
        mvc.perform(get("/api/admin/reportes/body-secret").with(user(actor))).andExpect(status().isOk())
                .andExpect(jsonPath("$.deudaTotal").value(49.36)).andExpect(jsonPath("$.empresas.length()").value(4))
                .andExpect(jsonPath("$.empresas[0].creditoDisponible").value(5.00));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,actor.getAuthorities()));
        assertEquals(new BigDecimal("49.36"),contexto.getBean(BodySecretService.class).consultar().deudaTotal());
        verify(tx,times(2)).getTransaction(argThat(d->d.isReadOnly()&&d.getIsolationLevel()==4096));
    }
    @ParameterizedTest @EnumSource(value=RolUsuario.class,names={"ADMINISTRADOR","LECTOR"})
    void configuracionInvalidaNoConsultaSql(RolUsuario rol) throws Exception {
        doThrow(BodySecretNoDisponible.configuracion()).when(contexto.getBean(ConfiguracionBodySecret.class)).miembrosValidados();
        mvc.perform(get("/api/admin/reportes/body-secret").with(user(actor(rol)))).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("BODY_SECRET_CONFIGURACION_INVALIDA")).andExpect(jsonPath("$.deudaTotal").doesNotExist());
        verifyNoInteractions(contexto.getBean(BodySecretRepository.class),contexto.getBean(ReporteDeudoresRepository.class),contexto.getBean(PlatformTransactionManager.class));
    }
    @Test void lectorSigueSinPermisosDeEscrituraOExportacion() throws Exception {
        for(String ruta:List.of("/api/clientes","/api/cobranzas","/api/admin/usuarios","/api/admin/pagos/1/reversion","/api/admin/guias/1/anulacion","/api/admin/reportes/body-secret"))
            mvc.perform(post(ruta).with(user(actor(RolUsuario.LECTOR)))
                    .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reportes/cobranzas/exportacion").with(user(actor(RolUsuario.LECTOR)))).andExpect(status().isForbidden());
        mvc.perform(put("/api/clientes/1").with(user(actor(RolUsuario.LECTOR)))
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isForbidden());
    }
}
