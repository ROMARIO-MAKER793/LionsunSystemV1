package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.operaciones.dto.MovimientosGuiasClienteResponse.*;
import com.lionsun.operaciones.repository.MovimientosGuiasClienteRepository;
import com.lionsun.operaciones.service.MovimientosGuiasClienteService;
import com.lionsun.operaciones.service.impl.MovimientosGuiasClienteServiceImpl;
import com.lionsun.testsupport.ContainerOnlyDriver;
import com.lionsun.testsupport.IsolatedSqlServer;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@Isolated("Un solo SQL Server efimero")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RolLectorIT {
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext context;
    private String capability;
    private final String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String secret = "Ls!" + UUID.randomUUID() + "x9";
    private final HttpClient http = HttpClient.newHttpClient();
    private final com.lionsun.testsupport.SesionesPrueba sesiones = new com.lionsun.testsupport.SesionesPrueba();
    private final JsonMapper json = JsonMapper.builder().build();
    private JdbcTemplate jdbc;
    private int port, admin, seller, c1, c2, vacio, a, b, c, ajCargo, opCargo;




    private int lector, inactivo;
    private final Map<String,HttpClient> clientesHttp = new HashMap<>();
    @BeforeAll void iniciar() throws Exception {
        sql = IsolatedSqlServer.newContainer(); sql.start();
        try (var cn = DriverManager.getConnection(sql.getJdbcUrl(), sql.getUsername(), sql.getPassword());
                var st = cn.createStatement()) {
            st.execute("CREATE DATABASE [" + database + "]");
        }
        capability = ContainerOnlyDriver.authorize(sql, database);
        try (var cn = conexion(); var st = cn.createStatement()) {
            st.execute("ALTER DATABASE [" + database + "] SET ALLOW_SNAPSHOT_ISOLATION ON");
        }
        var dsPrevio = new org.springframework.jdbc.datasource.SimpleDriverDataSource(new ContainerOnlyDriver(), capability, sql.getUsername(), sql.getPassword());
        org.flywaydb.core.Flyway.configure().dataSource(dsPrevio).target("10").load().migrate();
        jdbc=new JdbcTemplate(dsPrevio);
        String hashPrevio=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode(secret);
        admin=usuario("admin.lector","ADMINISTRADOR",hashPrevio); seller=usuario("seller.lector","VENDEDOR",hashPrevio);
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->usuario("antes.lector","LECTOR",hashPrevio));
        context = new SpringApplicationBuilder(LionsunSystemV1Application.class).initializers(app -> {
            if (!sql.isRunning() || !(app instanceof GenericApplicationContext)) throw new IllegalStateException();
            var generic = (GenericApplicationContext) app;
            generic.registerBean("dataSource", HikariDataSource.class, () -> {
                var ds = new HikariDataSource(); ds.setDriverClassName(ContainerOnlyDriver.class.getName());
                ds.setJdbcUrl(capability); ds.setUsername(sql.getUsername()); ds.setPassword(sql.getPassword());
                ds.setMaximumPoolSize(3); return ds;
            }, def -> def.setDestroyMethodName("close"));
            Map<String,Object> props = new HashMap<>();
            for (String prefix : List.of("spring.datasource", "spring.flyway")) {
                props.put(prefix + ".url", capability);
                props.put(prefix + ".driver-class-name", ContainerOnlyDriver.class.getName());
                props.put(prefix + (prefix.endsWith("flyway") ? ".user" : ".username"), sql.getUsername());
                props.put(prefix + ".password", sql.getPassword());
            }
            props.put("spring.flyway.enabled", "true"); props.put("spring.flyway.clean-disabled", "true");
            props.put("spring.jpa.hibernate.ddl-auto", "validate"); props.put("spring.sql.init.mode", "never");
            props.put("LIONSUN_BOOTSTRAP_ADMIN", "false"); props.put("server.servlet.session.cookie.secure", "false"); props.put("server.port", "0");
            props.put("server.address", "127.0.0.1"); props.put("spring.main.banner-mode", "off");
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-lector-container", props));
        }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        var alta=enviar("POST","/api/admin/usuarios/lectores","admin.lector",json.writeValueAsString(Map.of("nombre","Dueño","username","lector.test","password",secret)),true);
        assertEquals(201,alta.statusCode(),alta.body()); lector=json.readTree(alta.body()).get("id").asInt();
        inactivo=usuario("inactive.lector","LECTOR",hashPrevio); jdbc.update("UPDATE dbo.usuario SET activo=0 WHERE id=?",inactivo);
        c1=cliente("Cliente lector",false); vacio=cliente("Sin actividad",true); a=guia("000123",c1,"100.00");
        int operacion=op("REGISTRAR_COBRANZA",null);
        int cobranza=id("INSERT dbo.cobranza(cliente_id,vendedor_id,operacion_id) OUTPUT INSERTED.id VALUES(?,?,?)",c1,seller,operacion);
        int pago=id("INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago) OUTPUT INSERTED.id VALUES(?,1,?,20,'EFECTIVO','2026-11-23')",cobranza,UUID.randomUUID().toString());
        jdbc.update("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) VALUES(?,?,?,1,20,'2026-11-23')",pago,a,operacion);
        b=cobranza;
    }
    private Connection conexion() throws SQLException {
        var p=new Properties(); p.setProperty("user",sql.getUsername()); p.setProperty("password",sql.getPassword());
        return new ContainerOnlyDriver().connect(capability,p);
    }
    @AfterAll void cerrar() { try { if(context!=null) context.close(); } finally { if(sql!=null) { if(capability!=null) ContainerOnlyDriver.revoke(capability); sql.stop(); } } }
    private int id(String q,Object... args) { return jdbc.queryForObject(q,Integer.class,args); }
    private int usuario(String n,String rol,String hash) { return id("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,?,?,1,0,SYSUTCDATETIME())",n,n,hash,rol); }
    private int cliente(String n,boolean activo) { return id("INSERT dbo.cliente(nombre,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,0,SYSUTCDATETIME())",n,activo); }
    private int op(String tipo,String motivo) {
        return id("INSERT dbo.operacion(actor_id,tipo,clave_idempotencia,huella_comando,motivo,registrado_en,recibo_json) OUTPUT INSERTED.id VALUES(?,?,?,CONVERT(binary(32),0),?,'2026-11-23T15:00:00','{}')",seller,tipo,UUID.randomUUID().toString(),motivo);
    }
    private int guia(String numero,int cliente,String monto) {
        int alta=op("REGISTRAR_GUIA",null);
        int g=id("INSERT dbo.venta(numero_guia,cliente_id,vendedor_id,fecha_entrega,cantidad_docenas,origen,operacion_alta_id,version) OUTPUT INSERTED.id VALUES(?,?,?,'2026-02-01',1,'NUEVA',?,0)",numero,cliente,seller,alta);
        ajuste(g,cliente,"INICIAL",monto,alta,1); return g;
    }
    private int ajuste(int guia,int cliente,String tipo,String monto,int operacion,int secuencia) {
        return id("INSERT dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) OUTPUT INSERTED.id VALUES(?,?,?,?,CONVERT(decimal(19,2),?),?,?)",guia,cliente,operacion,tipo,monto,java.sql.Date.valueOf(tipo.equals("INICIAL")?"2026-01-01":"2026-11-23"),secuencia);
    }
    private HttpResponse<String> enviar(String metodo,String ruta,String user,String body,boolean csrf) throws Exception {
        var cliente=http;
        String cookie=sesiones.cookie("http://127.0.0.1:"+port,user,secret);
        var r=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).header("Cookie",cookie);
        if(csrf) {
            var token=cliente.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/auth/csrf")).header("Cookie",cookie).GET().build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,token.statusCode()); var nodo=json.readTree(token.body());
            r.header(nodo.get("headerName").asText(),nodo.get("token").asText());
        }
        if(!metodo.equals("GET")) r.header("Content-Type","application/json").header("Idempotency-Key",UUID.randomUUID().toString());
        return cliente.send(r.method(metodo,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    private List<String> filas() {
        var estado=new ArrayList<String>();
        for(String tabla:List.of("usuario","cliente","venta","ajuste","cobranza","pago","aplicacion_pago","compensacion_aplicacion","reversion_pago","operacion","historial_cambio"))
            estado.add(jdbc.queryForObject("SELECT COALESCE((SELECT * FROM dbo."+tabla+" ORDER BY id FOR JSON PATH),'[]')",String.class));
        return estado;
    }
    @Test void migracionConservaRolesYRechazaOtros() {
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE success=1 AND version='11'",Integer.class));
        assertEquals("12",jdbc.queryForObject("SELECT TOP(1) version FROM dbo.flyway_schema_history WHERE success=1 AND version IS NOT NULL ORDER BY installed_rank DESC",String.class));
        assertEquals("ADMINISTRADOR",jdbc.queryForObject("SELECT rol FROM dbo.usuario WHERE id=?",String.class,admin));
        assertEquals("VENDEDOR",jdbc.queryForObject("SELECT rol FROM dbo.usuario WHERE id=?",String.class,seller));
        assertEquals("LECTOR",jdbc.queryForObject("SELECT rol FROM dbo.usuario WHERE id=?",String.class,lector));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->jdbc.update("UPDATE dbo.usuario SET rol='SUPERADMIN' WHERE id=?",lector));
        assertEquals(0,jdbc.queryForObject("SELECT CASE WHEN is_disabled=0 AND is_not_trusted=0 THEN 0 ELSE 1 END FROM sys.check_constraints WHERE name='ck_usuario_rol'",Integer.class));
    }
    @Test void consultasCompletasSinEscrituras() throws Exception {
        var antes=filas();
        var rutas=List.of("/api/auth/me","/api/auth/csrf","/api/clientes","/api/clientes/"+c1,"/api/guias/"+a,"/api/guias?numero=000123",
            "/api/clientes/"+c1+"/guias","/api/clientes/deudores","/api/clientes/"+c1+"/estado-cuenta","/api/clientes/"+c1+"/cobranzas","/api/cobranzas/"+b,
            "/api/clientes/"+c1+"/credito","/api/clientes/"+c1+"/credito/movimientos",
            "/api/admin/reportes/resumen?desde=2026-01-01&hasta=2026-11-23",
            "/api/admin/reportes/ventas?desde=2026-01-01&hasta=2026-11-23",
            "/api/admin/reportes/ventas/agrupaciones?desde=2026-01-01&hasta=2026-11-23&agruparPor=CLIENTE",
            "/api/admin/reportes/cobranzas?desde=2026-01-01&hasta=2026-11-23",
            "/api/admin/reportes/cobranzas/agrupaciones?desde=2026-01-01&hasta=2026-11-23&agruparPor=METODO",
            "/api/admin/reportes/deudores","/api/admin/reportes/deudores/"+c1+"/guias","/api/admin/clientes/"+c1+"/movimientos-guias");
        for(String ruta:rutas) { var respuesta=enviar("GET",ruta,"lector.test",null,false); assertEquals(200,respuesta.statusCode(),ruta+" "+respuesta.body()); }
        assertEquals(antes,filas());
    }
    @Test void todasLasEscriturasYAdministracionDenegadas() throws Exception {
        var antes=filas();
        for(String entrada:List.of("POST /api/clientes","PUT /api/clientes/"+c1,"PATCH /api/clientes/"+c1+"/estado","DELETE /api/clientes/"+c1,
                "POST /api/guias","PATCH /api/guias/"+a,"PATCH /api/guias/"+a+"/importe","POST /api/admin/guias/"+a+"/anulacion",
                "POST /api/cobranzas","POST /api/admin/pagos/1/reversion","POST /api/clientes/"+c1+"/credito/aplicaciones",
                "POST /api/admin/usuarios","POST /api/admin/usuarios/lectores","GET /api/admin/usuarios","GET /api/admin/usuarios/lectores","POST /api/bootstrap")) {
            var partes=entrada.split(" ",2); assertEquals(403,enviar(partes[0],partes[1],"lector.test",partes[0].equals("GET")?null:"{}",true).statusCode(),entrada);
        }
        assertEquals(antes,filas());
        assertEquals(401,enviar("GET","/api/auth/me","inactive.lector",null,false).statusCode());
    }
    @Test void altaSeguraYPermisosPrevios() throws Exception {
        for(String user:List.of("lector.test","seller.lector"))
            assertEquals(403,enviar("POST","/api/admin/usuarios/lectores",user,"{}",true).statusCode());
        String nombre="nuevo."+UUID.randomUUID().toString().substring(0,8);
        String cuerpo=json.writeValueAsString(Map.of("nombre","Lector individual","username",nombre,"password",secret));
        var creado=enviar("POST","/api/admin/usuarios/lectores","admin.lector",cuerpo,true);
        assertEquals(201,creado.statusCode(),creado.body()); var datos=json.readTree(creado.body());
        assertEquals("LECTOR",datos.get("rol").asText()); assertFalse(datos.has("password")); assertFalse(datos.has("passwordHash")); assertFalse(creado.body().contains(secret));
        String hash=jdbc.queryForObject("SELECT password_hash FROM dbo.usuario WHERE id=?",String.class,datos.get("id").asInt());
        assertTrue(context.getBean(PasswordEncoder.class).matches(secret,hash)); assertTrue(hash.startsWith("$2a$12$"));
        assertEquals(409,enviar("POST","/api/admin/usuarios/lectores","admin.lector",cuerpo,true).statusCode());
        assertEquals(400,enviar("POST","/api/admin/usuarios/lectores","admin.lector",json.writeValueAsString(Map.of("nombre","Lector","username","escalada.lector","password",secret,"rol","ADMINISTRADOR")),true).statusCode());
        String invalido=json.writeValueAsString(Map.of("nombre","Lector","username","bad.lector","password","corta"));
        var rechazo=enviar("POST","/api/admin/usuarios/lectores","admin.lector",invalido,true); assertEquals(400,rechazo.statusCode()); assertFalse(rechazo.body().contains("corta"));
        assertEquals(403,enviar("POST","/api/admin/usuarios/lectores","admin.lector",cuerpo,false).statusCode());
        assertEquals(200,enviar("GET","/api/admin/usuarios","admin.lector",null,false).statusCode());
        assertEquals(403,enviar("GET","/api/admin/reportes/deudores","seller.lector",null,false).statusCode());
        assertEquals(200,enviar("GET","/api/clientes/"+c1+"/estado-cuenta","seller.lector",null,false).statusCode());
        assertEquals(201,enviar("POST","/api/clientes","seller.lector",json.writeValueAsString(Map.of("nombre","Cliente vendedor")),true).statusCode());
        assertEquals(201,enviar("POST","/api/admin/usuarios","admin.lector",json.writeValueAsString(Map.of("nombre","Vendedor","username","v."+UUID.randomUUID().toString().substring(0,8),"password",secret)),true).statusCode());
    }
    @Test void serviciosNoPermitenEscrituraAlLector() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("lector.test","",AuthorityUtils.createAuthorityList("ROLE_LECTOR")));
        try {
            var usuarios=context.getBean(com.lionsun.identidad.service.UsuarioService.class);
            var clientes=context.getBean(com.lionsun.clientes.service.ClienteService.class);
            var guias=context.getBean(com.lionsun.guias.service.GuiaService.class);
            List<org.junit.jupiter.api.function.Executable> operaciones=List.of(()->usuarios.listar(),()->usuarios.crearLector(null),()->usuarios.crearVendedor(null),
                ()->clientes.crear("x",null),()->clientes.editar(c1,"x",null),()->clientes.cambiarEstado(c1,"x",null),
                ()->guias.registrar("x",null),()->guias.corregir(a,"x",null),()->guias.corregirImporte(a,"x",null),
                ()->context.getBean(com.lionsun.cobranzas.service.PagoService.class).registrar("x",null),
                ()->context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class).aplicar(c1,"x",null),
                ()->context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class).revertir(1,"x",null),
                ()->context.getBean(com.lionsun.guias.service.AnulacionGuiaService.class).anular(a,"x",null));
            for(var operacion:operaciones) assertThrows(org.springframework.security.access.AccessDeniedException.class,operacion);
        } finally { SecurityContextHolder.clearContext(); }
    }
}
