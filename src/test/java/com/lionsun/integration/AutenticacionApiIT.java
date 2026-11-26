package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.testsupport.ContainerOnlyDriver;
import com.lionsun.testsupport.IsolatedSqlServer;
import com.zaxxer.hikari.HikariDataSource;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

/** Contrato HTTP real, sin sustituir filtros ni almacenar credenciales en disco. */
@Tag("integration")
@Isolated("Un SQL Server efimero, sin suites financieras")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AutenticacionApiIT {
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext contexto;
    private String capability;
    private String origen;
    private JdbcTemplate jdbc;
    private final String database="lionsun_f1_"+UUID.randomUUID().toString().replace("-","");
    private final String password="Ls!"+UUID.randomUUID()+"x9";
    private final JsonMapper json=JsonMapper.builder().build();
    private final java.util.concurrent.atomic.AtomicInteger verificaciones=new java.util.concurrent.atomic.AtomicInteger();
    private final Map<String,jakarta.servlet.http.HttpSession> sesionesObservadas=new java.util.concurrent.ConcurrentHashMap<>();
    private final java.nio.file.Path mediciones=java.nio.file.Path.of("target/sec-perf-02-http-"+System.currentTimeMillis()+".jsonl");
    private String faseMedicion;
    private String pasoMedicion="medida";
    private record Navegacion(HttpClient http,CookieManager cookies,Map<String,String> cuenta) {}
    private record Token(String cabecera,String valor) {}

    @BeforeAll void iniciar() throws Exception {
        sql=IsolatedSqlServer.newContainer(); sql.start();
        try(var cn=DriverManager.getConnection(sql.getJdbcUrl(),sql.getUsername(),sql.getPassword());var st=cn.createStatement()) {
            st.execute("CREATE DATABASE ["+database+"]");
        }
        capability=ContainerOnlyDriver.authorize(sql,database);
        var propiedades=new Properties(); propiedades.setProperty("user",sql.getUsername()); propiedades.setProperty("password",sql.getPassword());
        try(var cn=new ContainerOnlyDriver().connect(capability,propiedades);var st=cn.createStatement()) {
            st.execute("ALTER DATABASE ["+database+"] SET ALLOW_SNAPSHOT_ISOLATION ON");
        }
        abrirContexto(false);
        String hash=contexto.getBean(PasswordEncoder.class).encode(password);
        usuario("admin.auth","ADMINISTRADOR",true,hash); usuario("seller.auth","VENDEDOR",true,hash);
        usuario("lector.auth","LECTOR",true,hash); usuario("inactive.auth","LECTOR",false,hash);
        usuario("revocar.auth","ADMINISTRADOR",true,hash);
    }

    private void abrirContexto(boolean baselineBasic) {
        contexto=new SpringApplicationBuilder(LionsunSystemV1Application.class).initializers(app->{
            if(!sql.isRunning() || !(app instanceof GenericApplicationContext)) throw new IllegalStateException();
            ((GenericApplicationContext)app).registerBean("dataSource",HikariDataSource.class,()->{
                var ds=new HikariDataSource(); ds.setDriverClassName(ContainerOnlyDriver.class.getName());
                ds.setJdbcUrl(capability); ds.setUsername(sql.getUsername()); ds.setPassword(sql.getPassword());
                ds.setMaximumPoolSize(3); return ds;
            },def->def.setDestroyMethodName("close"));
            var generico=(GenericApplicationContext)app;
            generico.registerBean("contadorPasswordPrueba",org.springframework.beans.factory.config.BeanPostProcessor.class,
                    ()->new org.springframework.beans.factory.config.BeanPostProcessor() {
                        @Override public Object postProcessAfterInitialization(Object bean,String nombre) {
                            if(!(bean instanceof PasswordEncoder encoder))return bean;
                            return new PasswordEncoder() {
                                public String encode(CharSequence raw){return encoder.encode(raw);}
                                public boolean matches(CharSequence raw,String encoded){verificaciones.incrementAndGet();return encoder.matches(raw,encoded);}
                            };
                        }
                    });
            generico.registerBean("observadorSesionPrueba",jakarta.servlet.Filter.class,()->(request,response,chain)->{
                chain.doFilter(request,response);
                var sesion=((jakarta.servlet.http.HttpServletRequest)request).getSession(false);
                if(sesion!=null)sesionesObservadas.put(sesion.getId(),sesion);
            });
            if(baselineBasic) {
                // Baseline aislado: nunca se habilita Basic en la aplicación productiva.
                generico.addBeanFactoryPostProcessor(factory->((org.springframework.beans.factory.support.DefaultListableBeanFactory)factory).removeBeanDefinition("identityFilterChain"));
                generico.registerBean("baselineBasicPrueba",org.springframework.security.web.SecurityFilterChain.class,()->{
                    try {
                        return generico.getBean(org.springframework.security.config.annotation.web.builders.HttpSecurity.class)
                                .sessionManagement(s->s.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(a->a.anyRequest().hasRole("ADMINISTRADOR"))
                                .httpBasic(org.springframework.security.config.Customizer.withDefaults())
                                .formLogin(f->f.disable()).logout(l->l.disable()).build();
                    } catch(Exception ex){throw new IllegalStateException("No se pudo iniciar baseline aislado",ex);}
                });
            }
            Map<String,Object> props=new HashMap<>();
            for(String prefix:List.of("spring.datasource","spring.flyway")) {
                props.put(prefix+".url",capability); props.put(prefix+".driver-class-name",ContainerOnlyDriver.class.getName());
                props.put(prefix+(prefix.endsWith("flyway")?".user":".username"),sql.getUsername());
                props.put(prefix+".password",sql.getPassword());
            }
            props.put("spring.flyway.enabled","true"); props.put("spring.flyway.clean-disabled","true");
            props.put("spring.jpa.hibernate.ddl-auto","validate"); props.put("spring.sql.init.mode","never");
            props.put("LIONSUN_BOOTSTRAP_ADMIN","false"); props.put("server.servlet.session.cookie.secure", "false"); props.put("server.port","0"); props.put("server.address","127.0.0.1");
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-auth-container",props));
        }).run();
        origen="http://127.0.0.1:"+contexto.getEnvironment().getProperty("local.server.port");
        jdbc=new JdbcTemplate(contexto.getBean(DataSource.class));
    }

    private void usuario(String username,String rol,boolean activo,String hash) {
        jdbc.update("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) VALUES(?,?,?,?,?,0,SYSUTCDATETIME())",
                username,username,hash,rol,activo);
    }

    @AfterAll void cerrar() {
        try { if(contexto!=null) contexto.close(); }
        finally { if(sql!=null) { if(capability!=null) ContainerOnlyDriver.revoke(capability); sql.stop(); } }
    }

    private Navegacion nueva() {
        var cookies=new CookieManager(null,CookiePolicy.ACCEPT_ALL);
        return new Navegacion(HttpClient.newBuilder().cookieHandler(cookies).build(),cookies,new HashMap<>());
    }

    private HttpResponse<String> enviar(Navegacion n,String metodo,String ruta,String user,String clavePassword,
            Token csrf,String key,String body) throws Exception {
        if(user!=null && !Objects.equals(n.cuenta().get("username"),user)) {
            var login=login(n,user,clavePassword);
            if(login.statusCode()!=204) return login;
        }
        var r=HttpRequest.newBuilder(URI.create(origen+ruta)).header("Accept","application/json").header("Referer",origen+"/");
        if(csrf!=null) r.header(csrf.cabecera(),csrf.valor());
        if(key!=null) r.header("Idempotency-Key",key);
        if(!metodo.equals("GET")) r.header("Origin",origen).header("Content-Type",ruta.equals("/api/auth/login")?"application/x-www-form-urlencoded":"application/json");
        var solicitud=r.method(metodo,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build();
        long inicio=System.nanoTime();
        var respuesta=n.http().send(solicitud,HttpResponse.BodyHandlers.ofString());
        if(faseMedicion!=null)registrar(faseMedicion,pasoMedicion,metodo,ruta,respuesta.statusCode(),inicio);
        return respuesta;
    }

    private HttpResponse<String> login(Navegacion n,String username,String clave) throws Exception {
        var token=csrf(n,null);
        var r=enviar(n,"POST","/api/auth/login",null,null,token,null,
                "username="+URLEncoder.encode(username,StandardCharsets.UTF_8)+"&password="+URLEncoder.encode(clave,StandardCharsets.UTF_8));
        n.cuenta().clear(); if(r.statusCode()==204)n.cuenta().put("username",username);
        return r;
    }

    private HttpResponse<String> get(Navegacion n,String ruta,String user) throws Exception {
        return enviar(n,"GET",ruta,user,password,null,null,null);
    }

    private Token csrf(Navegacion n,String user) throws Exception {
        var respuesta=get(n,"/api/auth/csrf",user); assertEquals(200,respuesta.statusCode());
        var nodo=json.readTree(respuesta.body());
        assertEquals("X-XSRF-TOKEN",nodo.get("headerName").asText()); assertEquals("_csrf",nodo.get("parameterName").asText());
        assertFalse(nodo.get("token").asText().isBlank());
        return new Token(nodo.get("headerName").asText(),nodo.get("token").asText());
    }

    private String cliente(String nombre) { return json.writeValueAsString(Map.of("nombre",nombre)); }
    private List<String> estado() {
        var filas=new ArrayList<String>();
        for(String tabla:List.of("usuario","cliente","venta","ajuste","pago","cobranza","aplicacion_pago","compensacion_aplicacion","reversion_pago","operacion","historial_cambio"))
            filas.add(jdbc.queryForObject("SELECT COALESCE((SELECT * FROM dbo."+tabla+" ORDER BY id FOR JSON PATH),'[]')",String.class));
        return filas;
    }
    private void conSesion(Navegacion n) {
        var cookie=n.cookies().getCookieStore().getCookies().stream().filter(c->c.getName().equals("JSESSIONID")).findFirst().orElseThrow();
        assertTrue(cookie.isHttpOnly()); assertFalse(cookie.getSecure()); assertEquals("/",cookie.getPath());
    }

    @Test @Order(1) void identidadCredencialesYUsuarioInactivo() throws Exception {
        for(String user:List.of("admin.auth","seller.auth","lector.auth")) {
            var n=nueva(); var respuesta=get(n,"/api/auth/me",user); assertEquals(200,respuesta.statusCode());
            var identidad=json.readTree(respuesta.body());
            Set<String> campos=new HashSet<>(); identidad.propertyNames().forEach(campos::add);
            assertEquals(Set.of("id","nombre","username","rol","activo"),campos);
            assertEquals(user,identidad.get("username").asText()); assertTrue(identidad.get("activo").asBoolean());
            assertFalse(respuesta.body().contains(password)); conSesion(n);
        }
        var n=nueva();
        var incorrecta=login(n,"seller.auth",password+"incorrecta");
        assertEquals(401,incorrecta.statusCode()); assertTrue(incorrecta.headers().firstValue("WWW-Authenticate").isEmpty());
        assertEquals(401,get(n,"/api/auth/me",null).statusCode());
        assertEquals(401,get(n,"/api/auth/me","inactive.auth").statusCode());
        assertEquals(401,login(n,"inactive.auth",password).statusCode());
        assertEquals(200,get(n,"/api/auth/csrf",null).statusCode());
    }

    @Test @Order(2) void cookieTokenCabeceraYPostProtegido() throws Exception {
        var n=nueva(); assertEquals(200,get(n,"/api/clientes","seller.auth").statusCode());
        var antes=estado(); String body=cliente("CSRF valido"); String key=UUID.randomUUID().toString();
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,null,key,body).statusCode());
        var token=csrf(n,"seller.auth");
        var cookie=n.cookies().getCookieStore().getCookies().stream().filter(c->c.getName().equals("XSRF-TOKEN")).findFirst().orElseThrow();
        assertEquals("/",cookie.getPath()); assertTrue(cookie.isHttpOnly()); assertFalse(cookie.getSecure()); // HTTP local; HTTPS no se simula.
        assertFalse(Objects.equals(cookie.getValue(),token.valor()),"El JSON debe estar enmascarado; no imprimir token ni cookie");
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,null,key,body).statusCode());
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,new Token(token.cabecera(),"invalido"),key,body).statusCode());
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,new Token(token.cabecera(),cookie.getValue()),key,body).statusCode());
        assertEquals(403,enviar(nueva(),"POST","/api/clientes","seller.auth",password,token,key,body).statusCode());
        var anonima=nueva(); anonima.cookies().getCookieStore().add(URI.create(origen),cookie);
        assertEquals(401,enviar(anonima,"POST","/api/clientes",null,null,token,key,body).statusCode());
        assertTrue(antes.equals(estado()),"Los rechazos no deben modificar datos");
        assertEquals(201,enviar(n,"POST","/api/clientes","seller.auth",password,token,key,body).statusCode());
        conSesion(n);
    }

    @Test @Order(3) void rolesSeAplicanEnBackend() throws Exception {
        var antes=estado(); String reporte="/api/admin/reportes/resumen?desde=2026-01-01&hasta=2026-11-23";
        for(String user:List.of("admin.auth","lector.auth")) assertEquals(200,get(nueva(),reporte,user).statusCode());
        assertEquals(403,get(nueva(),reporte,"seller.auth").statusCode());
        var lector=nueva(); var token=csrf(lector,"lector.auth");
        assertEquals(200,get(lector,"/api/clientes","lector.auth").statusCode());
        assertEquals(403,enviar(lector,"POST","/api/clientes","lector.auth",password,token,UUID.randomUUID().toString(),cliente("Prohibido")).statusCode());
        assertEquals(403,get(lector,"/api/admin/usuarios","lector.auth").statusCode());
        assertEquals(403,get(nueva(),"/api/admin/usuarios","seller.auth").statusCode());
        assertEquals(200,get(nueva(),"/api/admin/usuarios","admin.auth").statusCode());
        assertEquals(antes,estado());
    }

    @Test @Order(4) void reintentoIdempotenteYConflictoSeguro() throws Exception {
        var n=nueva(); String key=UUID.randomUUID().toString(); String body=cliente("Idempotencia "+UUID.randomUUID());
        long clientes=jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.cliente",Long.class);
        long operaciones=jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.operacion",Long.class);
        long auditorias=jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.historial_cambio",Long.class);
        var primero=enviar(n,"POST","/api/clientes","seller.auth",password,csrf(n,"seller.auth"),key,body);
        assertEquals(201,primero.statusCode());
        var despues=estado();
        var replay=enviar(n,"POST","/api/clientes","seller.auth",password,csrf(n,"seller.auth"),key,body);
        assertEquals(201,replay.statusCode()); assertEquals(primero.body(),replay.body()); assertEquals(despues,estado());
        var conflicto=enviar(n,"POST","/api/clientes","seller.auth",password,csrf(n,"seller.auth"),key,cliente("Contenido distinto"));
        assertEquals(409,conflicto.statusCode()); assertFalse(conflicto.body().contains(password));
        for(String campo:List.of("password_hash","huella_comando","recibo_json","stackTrace")) assertFalse(conflicto.body().contains(campo));
        assertEquals(despues,estado());
        assertEquals(clientes+1,jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.cliente",Long.class));
        assertEquals(operaciones+1,jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.operacion",Long.class));
        assertEquals(auditorias+1,jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.historial_cambio",Long.class));
    }

    @Test @Order(5) void logoutDelServidorImpideReplayYLoginRotaLaSesion() throws Exception {
        var n=nueva(); assertEquals(200,get(n,"/api/auth/me","lector.auth").statusCode()); csrf(n,"lector.auth");
        String anterior=n.cookies().getCookieStore().getCookies().stream().filter(c->c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertEquals(200,get(n,"/api/auth/me",null).statusCode());
        assertEquals(204,login(n,"lector.auth",password).statusCode());
        String nueva=n.cookies().getCookieStore().getCookies().stream().filter(c->c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertFalse(Objects.equals(anterior,nueva),"La sesión debe rotar; no imprimir identificadores");
        var logout=enviar(n,"POST","/api/auth/logout",null,null,csrf(n,null),null,null);
        assertEquals(204,logout.statusCode()); n.cuenta().clear();
        assertEquals(401,get(n,"/api/auth/me",null).statusCode());
        var replay=HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(origen+"/api/auth/me")).header("Cookie","JSESSIONID="+nueva).GET().build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(401,replay.statusCode());
        assertEquals(204,login(n,"lector.auth",password).statusCode());
        assertEquals(403,get(n,"/logout","lector.auth").statusCode());
        conSesion(n);
    }

    @Test @Order(6) void desactivacionYCambioDeRolRevocanEnLaSiguientePeticion() throws Exception {
        var n=nueva(); assertEquals(204,login(n,"revocar.auth",password).statusCode());
        assertEquals(200,get(n,"/api/admin/reportes/deudores",null).statusCode());
        try {
            jdbc.update("UPDATE dbo.usuario SET activo=0 WHERE username='revocar.auth'");
            assertEquals(401,get(n,"/api/auth/me",null).statusCode());
            jdbc.update("UPDATE dbo.usuario SET activo=1,rol='LECTOR' WHERE username='revocar.auth'");
            assertEquals(204,login(n,"revocar.auth",password).statusCode());
            assertEquals(200,get(n,"/api/admin/reportes/deudores",null).statusCode());
            jdbc.update("UPDATE dbo.usuario SET rol='VENDEDOR' WHERE username='revocar.auth'");
            assertEquals(401,get(n,"/api/admin/reportes/deudores",null).statusCode());
            assertEquals(204,login(n,"revocar.auth",password).statusCode());
            assertEquals(403,get(n,"/api/admin/reportes/deudores",null).statusCode());
        } finally { jdbc.update("UPDATE dbo.usuario SET activo=1,rol='ADMINISTRADOR' WHERE username='revocar.auth'"); }
    }

    @Test @Order(7) void expiracionRealPorInactividadNoReutilizaCookie() throws Exception {
        var n=nueva(); assertEquals(204,login(n,"lector.auth",password).statusCode());
        assertEquals(200,get(n,"/api/auth/me",null).statusCode());
        String id=n.cookies().getCookieStore().getCookies().stream().filter(c->c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        var sesion=sesionesObservadas.get(id); assertNotNull(sesion);
        sesion.setMaxInactiveInterval(1); // Solo la sesión del servidor efímero de este caso.
        Thread.sleep(1300);
        assertEquals(401,get(n,"/api/auth/me",null).statusCode());
        assertEquals(204,login(n,"lector.auth",password).statusCode());
    }

    @Test @Order(8) void reiniciarServidorNoRestauraSesionesEnDisco() throws Exception {
        var n=nueva(); assertEquals(204,login(n,"lector.auth",password).statusCode());
        contexto.close(); abrirContexto(false);
        assertEquals(401,get(n,"/api/auth/me",null).statusCode());
        assertEquals(204,login(n,"lector.auth",password).statusCode());
    }

    private void registrar(String fase,String paso,String metodo,String ruta,int status,long inicio) throws Exception {
        double ms=(System.nanoTime()-inicio)/1_000_000.0;
        var registro=Map.of("fase",fase,"paso",paso,"metodo",metodo,"ruta",ruta,"status",status,
                "total_cliente_ms",Math.round(ms*10)/10.0,"instanteUtc",java.time.Instant.now().toString(),"entorno","sql-efimero");
        java.nio.file.Files.writeString(mediciones,json.writeValueAsString(registro)+"\n",
                java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);
    }

    private tools.jackson.databind.JsonNode sinInstante(String cuerpo) {
        var nodo=json.readTree(cuerpo);
        ((tools.jackson.databind.node.ObjectNode)nodo).remove("consultadoEn");
        return nodo;
    }

    @Test @Order(9) void chromeConAngularCompiladoRolesRestauracionYLogout() throws Exception {
        Assumptions.assumeTrue(java.nio.file.Files.exists(java.nio.file.Path.of("C:/Program Files/Google/Chrome/Application/chrome.exe")),"Chrome no disponible");
        assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of("frontend/dist/frontend/browser/index.html")),"Compilar Angular antes de esta integración");
        var builder=new ProcessBuilder("node.exe","dev/sesion-chrome.tests.mjs").redirectErrorStream(true);
        builder.environment().put("LIONSUN_TEST_ORIGIN",origen); builder.environment().put("LIONSUN_TEST_PASSWORD",password);
        var proceso=builder.start();
        try {
            assertTrue(proceso.waitFor(60,java.util.concurrent.TimeUnit.SECONDS),"Chrome no terminó en el plazo de la prueba");
            String salida=new String(proceso.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
            assertFalse(salida.contains(password),"La prueba no debe imprimir la contraseña efímera");
            assertEquals(0,proceso.exitValue(),salida); assertTrue(salida.contains("CHROME_SESION_OK"),salida);
            System.out.println(salida);
        } finally { if(proceso.isAlive())proceso.destroyForcibly(); }
    }

    @Test @Order(10) void rendimientoComparadoConMismosReportesYBaseEfimera() throws Exception {
        List<String> rutas=List.of("/api/admin/reportes/resumen?desde=2026-11-25&hasta=2026-11-25",
                "/api/admin/reportes/deudores?orden=DEUDA&page=0&size=5",
                "/api/admin/reportes/cobranzas?desde=2026-11-25&hasta=2026-11-25&page=0&size=5");
        var respuestasBaseline=new HashMap<String,tools.jackson.databind.JsonNode>();
        contexto.close(); abrirContexto(true); verificaciones.set(0);
        try(var cliente=HttpClient.newHttpClient()) {
            String basic="Basic "+Base64.getEncoder().encodeToString(("admin.auth:"+password).getBytes(StandardCharsets.UTF_8));
            for(int ronda=0;ronda<6;ronda++)for(String ruta:rutas) {
                var solicitud=HttpRequest.newBuilder(URI.create(origen+ruta)).header("Authorization",basic).GET().build();
                long inicio=System.nanoTime(); var r=cliente.send(solicitud,HttpResponse.BodyHandlers.ofString());
                registrar("basic",ronda==0?"calentamiento":"medida","GET",ruta,r.statusCode(),inicio);
                assertEquals(200,r.statusCode()); respuestasBaseline.put(ruta,sinInstante(r.body()));
            }
            assertEquals(18,verificaciones.get(),"Baseline: BCrypt por cada GET");
        }
        contexto.close(); abrirContexto(false); verificaciones.set(0);
        faseMedicion="sesion";
        try {
            var n=nueva(); pasoMedicion="login-inicial";
            var acceso=login(n,"admin.auth",password); assertEquals(204,acceso.statusCode());
            assertTrue(acceso.headers().allValues("Set-Cookie").stream().anyMatch(c->c.startsWith("JSESSIONID=") && c.contains("HttpOnly") && c.toLowerCase(Locale.ROOT).contains("samesite=lax")));
            for(int ronda=0;ronda<6;ronda++) {
                pasoMedicion=ronda==0?"calentamiento":"medida";
                for(String ruta:rutas) {
                    var r=get(n,ruta,null); assertEquals(200,r.statusCode());
                    assertTrue(respuestasBaseline.get(ruta).equals(sinInstante(r.body())),"Mismos datos financieros antes/después, salvo instante de consulta");
                }
            }
            assertEquals(1,verificaciones.get(),"Un login, ningún BCrypt repetido por GET");
            for(String rango:List.of("2026-11-24&hasta=2026-11-24","2026-11-19&hasta=2026-11-25","2026-11-01&hasta=2026-11-25","2026-11-25&hasta=2026-11-25")) {
                pasoMedicion="cambio-periodo";
                for(String reporte:List.of("resumen","cobranzas"))assertEquals(200,get(n,"/api/admin/reportes/"+reporte+"?desde="+rango,null).statusCode());
            }
            pasoMedicion="logout";
            assertEquals(204,enviar(n,"POST","/api/auth/logout",null,null,csrf(n,null),null,null).statusCode());
            assertEquals(401,get(n,"/api/auth/me",null).statusCode());
            pasoMedicion="nuevo-login"; assertEquals(204,login(n,"admin.auth",password).statusCode());
            assertEquals(200,get(n,rutas.getFirst(),null).statusCode()); assertEquals(2,verificaciones.get());
            System.out.println("SEC_PERF_02_MEDICIONES="+mediciones+"; entorno=SQL-efimero; baseline_matches=18; sesion_matches=2_con_dos_logins");
        } finally { faseMedicion=null; }
    }
}
