package com.lionsun.unit;

import com.lionsun.configuracion.ConfiguracionSeguridad;
import com.lionsun.configuracion.UsuarioAutenticado;
import com.lionsun.identidad.dto.EstadoAutenticacion;
import com.lionsun.identidad.entity.*;
import com.lionsun.identidad.repository.UsuarioRepository;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.*;
import org.springframework.core.env.MapPropertySource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.*;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/** Seguridad real y repositorio simulado: no crea DataSource ni toca SQL Server. */
class SesionSeguraTest {
    private static final String CLAVE = "clave-fixture-sesion-no-real";
    private static final String HASH = new BCryptPasswordEncoder(12).encode(CLAVE);
    private static final AtomicInteger VERIFICACIONES = new AtomicInteger();
    private AnnotationConfigWebApplicationContext contexto;
    private MockMvc mvc;
    private final JsonMapper json = JsonMapper.builder().build();
    private Map<String,Usuario> usuarios;

    @Configuration @EnableWebMvc @EnableWebSecurity
    @Import({ConfiguracionSeguridad.class, Receptor.class})
    static class Config {
        @Bean UsuarioRepository usuarios() { return mock(UsuarioRepository.class); }
        @Bean static BeanPostProcessor contarBCrypt() {
            return new BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean, String nombre) {
                    if (!(bean instanceof PasswordEncoder encoder)) return bean;
                    return new PasswordEncoder() {
                        @Override public String encode(CharSequence raw) { return encoder.encode(raw); }
                        @Override public boolean matches(CharSequence raw, String encoded) {
                            VERIFICACIONES.incrementAndGet(); return encoder.matches(raw, encoded);
                        }
                    };
                }
            };
        }
    }
    @RestController static class Receptor {
        @GetMapping("/api/auth/csrf") CsrfToken csrf(CsrfToken token) { return token; }
        @GetMapping({"/api/auth/me", "/api/admin/reportes/resumen", "/api/admin/reportes/deudores", "/api/admin/reportes/cobranzas", "/api/clientes"})
        Map<String,Object> lectura() { return Map.of("fixture", true); }
        @PostMapping("/api/clientes") @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
        Map<String,Object> escritura() { return Map.of("fixture", true); }
    }

    @BeforeEach void iniciar() {
        VERIFICACIONES.set(0);
        contexto = new AnnotationConfigWebApplicationContext();
        contexto.setServletContext(new MockServletContext());
        contexto.getEnvironment().getPropertySources().addFirst(new MapPropertySource("fixture-http",
                Map.of("server.servlet.session.cookie.secure", false)));
        contexto.register(Config.class); contexto.refresh();
        usuarios = new HashMap<>();
        for (var rol : RolUsuario.values()) {
            String nombre = rol.name().toLowerCase(Locale.ROOT);
            usuarios.put(nombre, Usuario.builder().id(rol.ordinal()+1).username(nombre).nombre("Fixture")
                    .rol(rol).activo(true).passwordHash(HASH).build());
        }
        var repo = contexto.getBean(UsuarioRepository.class);
        when(repo.findByUsername(anyString())).thenAnswer(inv -> Optional.ofNullable(usuarios.get(inv.getArgument(0))));
        when(repo.findEstadoAutenticacionByUsername(anyString())).thenAnswer(inv -> {
            var u = usuarios.get(inv.getArgument(0));
            return u == null ? Optional.empty() : Optional.of(new EstadoAutenticacion() {
                public Integer getId() { return u.getId(); }
                public Boolean getActivo() { return u.getActivo(); }
                public RolUsuario getRol() { return u.getRol(); }
            });
        });
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }
    @AfterEach void cerrar() { contexto.close(); }

    private final class Navegacion {
        MockHttpSession sesion;
        Map<String,jakarta.servlet.http.Cookie> cookies = new HashMap<>();
        MvcResult enviar(MockHttpServletRequestBuilder solicitud, String ruta) throws Exception {
            solicitud.servletPath(ruta);
            if (sesion != null && !sesion.isInvalid()) solicitud.session(sesion);
            cookies.values().forEach(solicitud::cookie);
            var resultado = mvc.perform(solicitud).andReturn();
            var actual = resultado.getRequest().getSession(false);
            sesion = actual instanceof MockHttpSession s && !s.isInvalid() ? s : null;
            for (var cookie : resultado.getResponse().getCookies()) {
                if (cookie.getMaxAge() == 0) cookies.remove(cookie.getName()); else cookies.put(cookie.getName(), cookie);
            }
            return resultado;
        }
        MvcResult get(String ruta) throws Exception { return enviar(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta), ruta); }
        String csrf() throws Exception {
            var r = get("/api/auth/csrf"); assertEquals(200, r.getResponse().getStatus());
            return json.readTree(r.getResponse().getContentAsString()).get("token").asText();
        }
        MvcResult login(String usuario, String clave) throws Exception {
            return enviar(post("/api/auth/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("username", usuario).param("password", clave).header("X-XSRF-TOKEN", csrf()), "/api/auth/login");
        }
        MvcResult postConToken(String ruta, String token) throws Exception {
            return enviar(post(ruta).header("X-XSRF-TOKEN", token).contentType(MediaType.APPLICATION_JSON).content("{}"), ruta);
        }
    }

    @Test void loginVerificaUnaVezYTodosLosGetReutilizanSesion() throws Exception {
        var n = new Navegacion(); assertEquals(204, n.login("administrador", CLAVE).getResponse().getStatus());
        assertEquals(1, VERIFICACIONES.get());
        var creado = (SecurityContext)n.sesion.getAttribute("SPRING_SECURITY_CONTEXT");
        assertNotNull(creado);
        assertTrue(creado.getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMINISTRADOR")));
        for (int i=0; i<3; i++) for (String ruta : List.of("/api/auth/me", "/api/admin/reportes/resumen", "/api/admin/reportes/deudores", "/api/admin/reportes/cobranzas"))
            assertEquals(200, n.get(ruta).getResponse().getStatus(), ruta);
        assertEquals(1, VERIFICACIONES.get());
        var contextoSesion = (SecurityContext)n.sesion.getAttribute("SPRING_SECURITY_CONTEXT");
        assertNull(contextoSesion.getAuthentication().getCredentials());
        assertInstanceOf(UsuarioAutenticado.class, contextoSesion.getAuthentication().getPrincipal());
        assertNull(((UsuarioAutenticado)contextoSesion.getAuthentication().getPrincipal()).getPassword());
        verify(contexto.getBean(UsuarioRepository.class), times(1)).findByUsername("administrador");
    }
    @Test void credencialesIncorrectasNoFiltranSecretosNiMantienenSesionAnterior() throws Exception {
        var n = new Navegacion(); n.login("administrador", CLAVE);
        var anterior = n.sesion;
        var fallo = n.login("administrador", "incorrecta").getResponse();
        assertEquals(401, fallo.getStatus()); assertTrue(anterior.isInvalid());
        assertFalse(fallo.getContentAsString().contains(CLAVE)); assertFalse(fallo.getContentAsString().contains(HASH));
        assertEquals(401, n.get("/api/auth/me").getResponse().getStatus());
    }
    @Test void accesoAnonimoYBasicAnteriorSonRechazadosSinCriptografia() throws Exception {
        var n = new Navegacion();
        assertEquals(200, n.get("/api/auth/csrf").getResponse().getStatus());
        assertEquals(401, n.get("/api/auth/me").getResponse().getStatus());
        assertEquals(401, n.enviar(get("/api/admin/reportes/resumen").header("Authorization", "Basic "+Base64.getEncoder().encodeToString(("administrador:"+CLAVE).getBytes(java.nio.charset.StandardCharsets.UTF_8))), "/api/admin/reportes/resumen").getResponse().getStatus());
        assertEquals(0, VERIFICACIONES.get());
    }
    @Test void loginExigeCsrfYElTokenPrevioSeInvalidaAlAutenticar() throws Exception {
        var n = new Navegacion(); String previo = n.csrf();
        assertEquals(403, n.enviar(post("/api/auth/login").param("username","administrador").param("password",CLAVE), "/api/auth/login").getResponse().getStatus());
        assertEquals(0, VERIFICACIONES.get());
        assertEquals(204, n.login("administrador", CLAVE).getResponse().getStatus());
        assertEquals(403, n.postConToken("/api/clientes", previo).getResponse().getStatus());
        String vigente = n.csrf();
        assertEquals(403, n.postConToken("/api/clientes", "invalido").getResponse().getStatus());
        assertEquals(403, n.postConToken("/api/clientes", n.cookies.get("XSRF-TOKEN").getValue()).getResponse().getStatus());
        assertEquals(201, n.postConToken("/api/clientes", vigente).getResponse().getStatus());
        assertTrue(n.cookies.get("XSRF-TOKEN").isHttpOnly());
        assertEquals("Lax", n.cookies.get("XSRF-TOKEN").getAttribute("SameSite"));
        assertEquals(1, VERIFICACIONES.get());
    }
    @Test void loginRotaIdDeSesionPreexistente() throws Exception {
        var n = new Navegacion(); n.sesion = new MockHttpSession(contexto.getServletContext());
        String previo = n.sesion.getId();
        assertEquals(204, n.login("administrador", CLAVE).getResponse().getStatus());
        assertFalse(Objects.equals(previo, n.sesion.getId()), "El ID debe rotar; no imprimir identificadores");
    }
    @Test void rolesSeConservanSinEscriturasParaLectorNiReportesParaVendedor() throws Exception {
        var lector = new Navegacion(); assertEquals(204, lector.login("lector", CLAVE).getResponse().getStatus());
        assertEquals(200, lector.get("/api/admin/reportes/resumen").getResponse().getStatus());
        assertEquals(403, lector.postConToken("/api/clientes", lector.csrf()).getResponse().getStatus());
        var vendedor = new Navegacion(); vendedor.login("vendedor", CLAVE);
        assertEquals(403, vendedor.get("/api/admin/reportes/resumen").getResponse().getStatus());
        assertEquals(201, vendedor.postConToken("/api/clientes", vendedor.csrf()).getResponse().getStatus());
    }
    @Test void desactivacionCambioDeRolOIdentidadInvalidanSesion() throws Exception {
        for (String cambio : List.of("activo", "rol", "id", "ausente")) {
            var n = new Navegacion(); usuarios.get("administrador").setActivo(true); usuarios.get("administrador").setRol(RolUsuario.ADMINISTRADOR);
            n.login("administrador", CLAVE); var anterior = n.sesion;
            var u = usuarios.get("administrador");
            switch (cambio) {
                case "activo" -> u.setActivo(false);
                case "rol" -> u.setRol(RolUsuario.LECTOR);
                case "id" -> u.setId(u.getId()+10);
                case "ausente" -> usuarios.remove("administrador");
            }
            assertEquals(401, n.get("/api/admin/reportes/resumen").getResponse().getStatus()); assertTrue(anterior.isInvalid());
        }
    }
    @Test void falloDeRevalidacionNoConcedeAccesoNiDestruyeSesionValida() throws Exception {
        var n = new Navegacion(); n.login("administrador", CLAVE);
        when(contexto.getBean(UsuarioRepository.class).findEstadoAutenticacionByUsername("administrador"))
                .thenThrow(new DataAccessResourceFailureException("detalle-interno-fixture"));
        var r = n.get("/api/admin/reportes/resumen").getResponse();
        assertEquals(503, r.getStatus()); assertFalse(r.getContentAsString().contains("detalle-interno-fixture")); assertNotNull(n.sesion);
        // El cierre no depende de que la base esté disponible.
        assertEquals(204, n.postConToken("/api/auth/logout", n.csrf()).getResponse().getStatus());
    }
    @Test void logoutRequiereCsrfInvalidaSesionYExigeNuevoLogin() throws Exception {
        var n = new Navegacion(); n.login("administrador", CLAVE); var anterior = n.sesion;
        assertEquals(403, n.postConToken("/api/auth/logout", "invalido").getResponse().getStatus());
        String token = n.csrf(); assertEquals(204, n.postConToken("/api/auth/logout", token).getResponse().getStatus());
        assertTrue(anterior.isInvalid()); assertEquals(401, n.get("/api/auth/me").getResponse().getStatus());
        assertEquals(403, n.postConToken("/api/clientes", token).getResponse().getStatus());
        assertEquals(204, n.login("administrador", CLAVE).getResponse().getStatus()); assertEquals(2, VERIFICACIONES.get());
    }
    @Test void cookieCsrfEsSecureYHttpOnlyEnConfiguracionHttps() throws Exception {
        try(var https = new AnnotationConfigWebApplicationContext()) {
            https.setServletContext(new MockServletContext());
            https.getEnvironment().getPropertySources().addFirst(new MapPropertySource("fixture-https", Map.of("server.servlet.session.cookie.secure", true)));
            https.register(Config.class); https.refresh();
            var seguro = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(https).apply(springSecurity()).build();
            var respuesta = seguro.perform(get("/api/auth/csrf").servletPath("/api/auth/csrf").secure(true)).andReturn().getResponse();
            assertEquals(200, respuesta.getStatus());
            var cookie = respuesta.getCookie("XSRF-TOKEN"); assertNotNull(cookie);
            assertTrue(cookie.getSecure()); assertTrue(cookie.isHttpOnly()); assertEquals("Lax", cookie.getAttribute("SameSite"));
        }
    }
}
