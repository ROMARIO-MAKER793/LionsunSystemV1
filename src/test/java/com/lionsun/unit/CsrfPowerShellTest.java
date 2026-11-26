package com.lionsun.unit;

import com.lionsun.configuracion.ConfiguracionSeguridad;
import com.lionsun.identidad.entity.*;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.identidad.dto.EstadoAutenticacion;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.Cookie;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/** Cadena real de seguridad, sin DataSource, servicios financieros ni SQL. */
class CsrfPowerShellTest {
    @Configuration @EnableWebMvc @EnableWebSecurity
    @Import({ConfiguracionSeguridad.class, Receptor.class})
    static class Config {
        @Bean UsuarioRepository usuarios() {
            var repo=mock(UsuarioRepository.class);
            var hash=new BCryptPasswordEncoder(12).encode("fixture-password");
            for(var rol:List.of(RolUsuario.ADMINISTRADOR,RolUsuario.LECTOR)) {
                String user=rol==RolUsuario.ADMINISTRADOR?"fixture-admin":"fixture-lector";
                when(repo.findByUsername(user)).thenReturn(Optional.of(Usuario.builder().id(1).username(user).nombre("Fixture").rol(rol).activo(true).passwordHash(hash).build()));
                when(repo.findEstadoAutenticacionByUsername(user)).thenReturn(Optional.of(new EstadoAutenticacion() {
                    public Integer getId() { return 1; }
                    public Boolean getActivo() { return true; }
                    public RolUsuario getRol() { return rol; }
                }));
            }
            return repo;
        }
    }
    @RestController static class Receptor {
        @GetMapping("/api/auth/me") Map<String,Object> me() {return Map.of("id",1);}
        @GetMapping("/api/auth/csrf") CsrfToken csrf(CsrfToken token) {return token;}
        @PostMapping({"/api/clientes","/api/guias","/api/cobranzas"}) Map<String,Object> post() {
            return Map.of("operacionId",1,"cliente",Map.of("id",1),"guia",Map.of("id",1),"pagoId",1);
        }
    }
    @Test void transportePowerShellContraFiltrosRealesSinPersistencia() throws Exception {
        try(var contexto=new AnnotationConfigWebApplicationContext()) {
            contexto.setServletContext(new MockServletContext());
            contexto.getEnvironment().getPropertySources().addFirst(new org.springframework.core.env.MapPropertySource("fixture-http",Map.of("server.servlet.session.cookie.secure",false)));
            contexto.register(Config.class); contexto.refresh();
            var mvc=org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
            var csrfLogger=(ch.qos.logback.classic.Logger)org.slf4j.LoggerFactory.getLogger("org.springframework.security.web.csrf.CsrfFilter");
            csrfLogger.setLevel(ch.qos.logback.classic.Level.DEBUG);
            var rotationLogger=(ch.qos.logback.classic.Logger)org.slf4j.LoggerFactory.getLogger("org.springframework.security.web.csrf.CsrfAuthenticationStrategy");
            rotationLogger.setLevel(ch.qos.logback.classic.Level.DEBUG);
            var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            var sesiones=new java.util.concurrent.ConcurrentHashMap<String,org.springframework.mock.web.MockHttpSession>();
            server.createContext("/", exchange -> {
                try {
                    var req=request(org.springframework.http.HttpMethod.valueOf(exchange.getRequestMethod()),exchange.getRequestURI().toString()).servletPath(exchange.getRequestURI().getPath());
                    exchange.getRequestHeaders().forEach((name,values)->values.forEach(value->req.header(name,value)));
                    var cookie=exchange.getRequestHeaders().getFirst("Cookie");
                    String idSesion=null;
                    if(cookie!=null) for(String par:cookie.split(";")) {
                        var p=par.trim().split("=",2); if(p.length==2) req.cookie(new Cookie(p[0],p[1]));
                        if(p.length==2 && p[0].equals("JSESSIONID")) idSesion=p[1];
                    }
                    if(idSesion!=null && sesiones.containsKey(idSesion) && !sesiones.get(idSesion).isInvalid()) req.session(sesiones.get(idSesion));
                    var cuerpo=exchange.getRequestBody().readAllBytes(); req.content(cuerpo);
                    if(Optional.ofNullable(exchange.getRequestHeaders().getFirst("Content-Type")).orElse("").startsWith("application/x-www-form-urlencoded")) {
                        for(String campo:new String(cuerpo,StandardCharsets.UTF_8).split("&")) {
                            var par=campo.split("=",2);
                            req.param(URLDecoder.decode(par[0],StandardCharsets.UTF_8),par.length==2?URLDecoder.decode(par[1],StandardCharsets.UTF_8):"");
                        }
                    }
                    var resultado=mvc.perform(req).andReturn();
                    var response=resultado.getResponse();
                    var actual=resultado.getRequest().getSession(false);
                    if(idSesion!=null)sesiones.remove(idSesion);
                    if(actual instanceof org.springframework.mock.web.MockHttpSession s && !s.isInvalid()) {
                        sesiones.put(s.getId(),s);
                        if(!Objects.equals(idSesion,s.getId())) exchange.getResponseHeaders().add("Set-Cookie","JSESSIONID="+s.getId()+"; Path=/; HttpOnly; SameSite=Lax");
                    }
                    System.out.println("FIXTURE metodo="+exchange.getRequestMethod()+" ruta="+exchange.getRequestURI().getPath()+" status="+response.getStatus()+" basic="+(exchange.getRequestHeaders().getFirst("Authorization")!=null)+" token="+(exchange.getRequestHeaders().getFirst("X-XSRF-TOKEN")!=null)+" cookie="+(cookie!=null)+" setCookie="+!response.getHeaders("Set-Cookie").isEmpty());
                    for(String name:response.getHeaderNames()) for(String value:response.getHeaders(name)) exchange.getResponseHeaders().add(name,value);
                    var data=response.getContentAsByteArray(); exchange.sendResponseHeaders(response.getStatus(),data.length==0?-1:data.length);
                    if(data.length>0)exchange.getResponseBody().write(data);
                } catch(Exception e) { exchange.sendResponseHeaders(500,-1); }
                finally { exchange.close(); }
            });
            server.start();
            try {
                var proceso=new ProcessBuilder("powershell.exe","-NoProfile","-File","dev/datos-inicio-security.tests.ps1","-Puerto",String.valueOf(server.getAddress().getPort())).redirectErrorStream(true).start();
                assertTrue(proceso.waitFor(60,java.util.concurrent.TimeUnit.SECONDS),"El cliente aislado no termino");
                String salida=new String(proceso.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
                assertEquals(0,proceso.exitValue(),salida);
                assertTrue(salida.contains("SEGURIDAD_OK"),salida);
            } finally {server.stop(0);csrfLogger.setLevel(null);rotationLogger.setLevel(null);}
        }
    }
}
