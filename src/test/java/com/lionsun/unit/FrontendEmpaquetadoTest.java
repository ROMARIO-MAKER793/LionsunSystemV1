package com.lionsun.unit;

import com.lionsun.configuracion.ConfiguracionSeguridad;
import com.lionsun.configuracion.ControladorFrontend;
import com.lionsun.identidad.repository.UsuarioRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

/** Cadena de seguridad y MVC reales; sin Spring Boot, DataSource, Docker ni SQL. */
class FrontendEmpaquetadoTest {
    @Configuration @EnableWebMvc @EnableWebSecurity
    @Import({ConfiguracionSeguridad.class, ControladorFrontend.class})
    static class Config implements WebMvcConfigurer {
        @Bean UsuarioRepository usuarios() { return mock(UsuarioRepository.class); }
        @Override public void addResourceHandlers(ResourceHandlerRegistry recursos) {
            recursos.addResourceHandler("/ui/**").addResourceLocations("classpath:/static/ui/");
        }
    }

    private AnnotationConfigWebApplicationContext contexto;
    private MockMvc mvc;

    @BeforeEach void iniciar() {
        contexto = new AnnotationConfigWebApplicationContext();
        contexto.setServletContext(new MockServletContext());
        contexto.register(Config.class);
        contexto.refresh();
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity()).build();
    }

    @AfterEach void cerrar() { contexto.close(); }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/app", "/app/clientes/17", "/app/guias/3/corregir",
            "/app/cobranzas/nueva", "/app/reportes/body-secret", "/app/ruta-desconocida"})
    void recargaDeNavegacionEntregaSoloElShell(String ruta) throws Exception {
        // MockMvc rechaza "/" en el builder, pero ese es el servletPath de la ruta raiz.
        var peticion = get(ruta).with(request -> {
            request.setServletPath(ruta);
            return request;
        });
        mvc.perform(peticion).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("fixture-shell-empaquetado")))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        verifyNoInteractions(contexto.getBean(UsuarioRepository.class));
    }

    @Test void headDeNavegacionYAssetFuncionan() throws Exception {
        mvc.perform(head("/app/clientes/17").servletPath("/app/clientes/17")).andExpect(status().isOk());
        mvc.perform(head("/ui/fixture.js").servletPath("/ui/fixture.js")).andExpect(status().isOk());
    }

    @Test void recursoEstaticoConservaContenidoYTipo() throws Exception {
        mvc.perform(get("/ui/fixture.js").servletPath("/ui/fixture.js")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/javascript"))
                .andExpect(content().string(containsString("fixture-asset-empaquetado")));
    }

    @Test void shellYAssetsNoRevalidanUnaSesionAnteriorContraSql() throws Exception {
        mvc.perform(get("/login").servletPath("/login").with(user("sesion-anterior")))
                .andExpect(status().isOk());
        mvc.perform(get("/ui/fixture.js").servletPath("/ui/fixture.js").with(user("sesion-anterior")))
                .andExpect(status().isOk());
        verifyNoInteractions(contexto.getBean(UsuarioRepository.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/ui/no-existe.js", "/ui/no-existe.css", "/app/no-existe.js"})
    void archivoInexistenteNoSeConvierteEnShell(String ruta) throws Exception {
        mvc.perform(get(ruta).servletPath(ruta)).andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("fixture-shell-empaquetado"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/clientes", "/api/no-existe", "/api/admin/reportes/resumen", "/.env", "/main.js"})
    void noSeAmpliaElAccesoAFueraDeLaUi(String ruta) throws Exception {
        mvc.perform(get(ruta).servletPath(ruta)).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
    }

    @Test void escrituraDeShellNoSeAutorizaAunqueTengaCsrf() throws Exception {
        mvc.perform(post("/app/clientes").servletPath("/app/clientes").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test void loginSigueExigiendoCsrfYBasicSigueDeshabilitado() throws Exception {
        mvc.perform(post("/api/auth/login").servletPath("/api/auth/login"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/clientes").servletPath("/api/clientes")
                .header("Authorization", "Basic Zml4dHVyZTpuby1yZWFs"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(contexto.getBean(UsuarioRepository.class));
    }
}
