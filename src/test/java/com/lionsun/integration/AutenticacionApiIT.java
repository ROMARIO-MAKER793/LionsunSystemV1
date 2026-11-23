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
class AutenticacionApiIT {
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext contexto;
    private String capability;
    private String origen;
    private JdbcTemplate jdbc;
    private final String database="lionsun_f1_"+UUID.randomUUID().toString().replace("-","");
    private final String password="Ls!"+UUID.randomUUID()+"x9";
    private final JsonMapper json=JsonMapper.builder().build();
    private record Navegacion(HttpClient http,CookieManager cookies) {}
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
        contexto=new SpringApplicationBuilder(LionsunSystemV1Application.class).initializers(app->{
            if(!sql.isRunning() || !(app instanceof GenericApplicationContext)) throw new IllegalStateException();
            ((GenericApplicationContext)app).registerBean("dataSource",HikariDataSource.class,()->{
                var ds=new HikariDataSource(); ds.setDriverClassName(ContainerOnlyDriver.class.getName());
                ds.setJdbcUrl(capability); ds.setUsername(sql.getUsername()); ds.setPassword(sql.getPassword());
                ds.setMaximumPoolSize(3); return ds;
            },def->def.setDestroyMethodName("close"));
            Map<String,Object> props=new HashMap<>();
            for(String prefix:List.of("spring.datasource","spring.flyway")) {
                props.put(prefix+".url",capability); props.put(prefix+".driver-class-name",ContainerOnlyDriver.class.getName());
                props.put(prefix+(prefix.endsWith("flyway")?".user":".username"),sql.getUsername());
                props.put(prefix+".password",sql.getPassword());
            }
            props.put("spring.flyway.enabled","true"); props.put("spring.flyway.clean-disabled","true");
            props.put("spring.jpa.hibernate.ddl-auto","validate"); props.put("spring.sql.init.mode","never");
            props.put("LIONSUN_BOOTSTRAP_ADMIN","false"); props.put("server.port","0"); props.put("server.address","127.0.0.1");
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-auth-container",props));
        }).run();
        origen="http://127.0.0.1:"+contexto.getEnvironment().getProperty("local.server.port");
        jdbc=new JdbcTemplate(contexto.getBean(DataSource.class));
        String hash=contexto.getBean(PasswordEncoder.class).encode(password);
        usuario("admin.auth","ADMINISTRADOR",true,hash); usuario("seller.auth","VENDEDOR",true,hash);
        usuario("lector.auth","LECTOR",true,hash); usuario("inactive.auth","LECTOR",false,hash);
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
        return new Navegacion(HttpClient.newBuilder().cookieHandler(cookies).build(),cookies);
    }

    private HttpResponse<String> enviar(Navegacion n,String metodo,String ruta,String user,String clavePassword,
            Token csrf,String key,String body) throws Exception {
        var r=HttpRequest.newBuilder(URI.create(origen+ruta)).header("Accept","application/json").header("Referer",origen+"/");
        if(user!=null) r.header("Authorization","Basic "+Base64.getEncoder().encodeToString((user+":"+clavePassword).getBytes(StandardCharsets.UTF_8)));
        if(csrf!=null) r.header(csrf.cabecera(),csrf.valor());
        if(key!=null) r.header("Idempotency-Key",key);
        if(!metodo.equals("GET")) r.header("Origin",origen).header("Content-Type","application/json");
        return n.http().send(r.method(metodo,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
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
    private void sinSesion(Navegacion n) {
        assertTrue(n.cookies().getCookieStore().getCookies().stream().noneMatch(c->c.getName().equals("JSESSIONID")));
    }

    @Test void identidadCredencialesYUsuarioInactivo() throws Exception {
        for(String user:List.of("admin.auth","seller.auth","lector.auth")) {
            var n=nueva(); var respuesta=get(n,"/api/auth/me",user); assertEquals(200,respuesta.statusCode());
            var identidad=json.readTree(respuesta.body());
            Set<String> campos=new HashSet<>(); identidad.propertyNames().forEach(campos::add);
            assertEquals(Set.of("id","nombre","username","rol","activo"),campos);
            assertEquals(user,identidad.get("username").asText()); assertTrue(identidad.get("activo").asBoolean());
            assertFalse(respuesta.body().contains(password)); sinSesion(n);
        }
        var n=nueva();
        var incorrecta=enviar(n,"GET","/api/auth/me","seller.auth",password+"incorrecta",null,null,null);
        assertEquals(401,incorrecta.statusCode()); assertTrue(incorrecta.headers().firstValue("WWW-Authenticate").orElse("").contains("Basic"));
        assertEquals(401,get(n,"/api/auth/me",null).statusCode());
        assertEquals(401,get(n,"/api/auth/me","inactive.auth").statusCode());
        assertEquals(401,get(n,"/api/auth/csrf","inactive.auth").statusCode());
    }

    @Test void cookieTokenCabeceraYPostProtegido() throws Exception {
        var n=nueva(); assertEquals(200,get(n,"/api/clientes","seller.auth").statusCode());
        var antes=estado(); String body=cliente("CSRF valido"); String key=UUID.randomUUID().toString();
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,null,key,body).statusCode());
        var token=csrf(n,"seller.auth");
        var cookie=n.cookies().getCookieStore().getCookies().stream().filter(c->c.getName().equals("XSRF-TOKEN")).findFirst().orElseThrow();
        assertEquals("/",cookie.getPath()); assertTrue(cookie.isHttpOnly()); assertFalse(cookie.getSecure()); // HTTP local; HTTPS no se simula.
        assertNotEquals(cookie.getValue(),token.valor()); // JSON enmascarado, cookie original.
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,null,key,body).statusCode());
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,new Token(token.cabecera(),"invalido"),key,body).statusCode());
        assertEquals(403,enviar(n,"POST","/api/clientes","seller.auth",password,new Token(token.cabecera(),cookie.getValue()),key,body).statusCode());
        assertEquals(403,enviar(nueva(),"POST","/api/clientes","seller.auth",password,token,key,body).statusCode());
        assertEquals(401,enviar(n,"POST","/api/clientes",null,null,token,key,body).statusCode());
        assertEquals(antes,estado());
        assertEquals(201,enviar(n,"POST","/api/clientes","seller.auth",password,token,key,body).statusCode());
        sinSesion(n);
    }

    @Test void rolesSeAplicanEnBackend() throws Exception {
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

    @Test void reintentoIdempotenteYConflictoSeguro() throws Exception {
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

    @Test void retirarBasicNoRevocaLasCredenciales() throws Exception {
        var n=nueva(); assertEquals(200,get(n,"/api/auth/me","lector.auth").statusCode()); csrf(n,"lector.auth");
        assertEquals(401,get(n,"/api/auth/me",null).statusCode());
        assertEquals(200,get(n,"/api/auth/me","lector.auth").statusCode());
        assertEquals(403,get(n,"/logout","lector.auth").statusCode());
        sinSesion(n);
    }
}
