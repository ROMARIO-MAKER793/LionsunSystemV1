package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.*;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository;
import com.lionsun.operaciones.service.ReporteCobranzasService;
import com.lionsun.operaciones.service.impl.ReporteCobranzasServiceImpl;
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
class ReporteCobranzasIT {
    @Test void exportacionCsvContrato() throws Exception {
        var r=get("/api/admin/reportes/cobranzas/exportacion?"+OCT,"admin.fc");
        assertEquals(200,r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertTrue(r.body().startsWith("\uFEFFFecha efectiva;"));
        assertEquals("4",r.headers().firstValue("X-Export-Rows").orElseThrow());
        assertTrue(r.headers().firstValue("Content-Disposition").orElse("").startsWith("attachment;"));
        assertEquals(400,get("/api/admin/reportes/cobranzas/exportacion?desde=2025-10-01&hasta=2025-11-01","admin.fc").statusCode());
    }
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext context;
    private String capability;
    private final String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String secret = "Ls!" + UUID.randomUUID() + "x9";
    private final HttpClient http = HttpClient.newHttpClient();
    private final com.lionsun.testsupport.SesionesPrueba sesiones = new com.lionsun.testsupport.SesionesPrueba();
    private final JsonMapper json = JsonMapper.builder().build();
    private JdbcTemplate jdbc;
    private int port, admin, seller, other, c1, c2, a, b, reverso;
    private static final String OCT = "desde=2025-10-01&hasta=2025-10-31";
    private static final String NOV = "desde=2025-11-01&hasta=2025-11-30";
    private static final String ROOT = "/api/admin/reportes/cobranzas?";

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
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-f6c-container", props));
        }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        String hash=context.getBean(PasswordEncoder.class).encode(secret);
        admin=usuario("admin.fc", "ADMINISTRADOR",hash); seller=usuario("seller.fc","VENDEDOR",hash); other=usuario("other.fc","VENDEDOR",hash);
        usuario("lector.fc","LECTOR",hash);
        c1=id("INSERT dbo.cliente(nombre,activo,version,creado_en) OUTPUT INSERTED.id VALUES('Uno',0,0,SYSUTCDATETIME())");
        c2=id("INSERT dbo.cliente(nombre,activo,version,creado_en) OUTPUT INSERTED.id VALUES('Dos',1,0,SYSUTCDATETIME())");
        a=pago(cobranza(c1,seller),1,"150.01","EFECTIVO","2025-10-10");
        int co=cobranza(c1,seller);
        b=pago(co,1,"100.02","YAPE","2025-10-10");
        pago(co,2,"10.05","PLIN","2025-10-10"); // Dos pagos reales de la misma cobranza.
        pago(cobranza(c2,other),1,"20.04","EFECTIVO","2025-10-10");
        int cero=pago(cobranza(c2,admin),1,"30.03","PLIN","2025-11-10");
        reverso=revertir(a); revertir(cero);
        int alta=op("REGISTRAR_GUIA");
        int guia=id("INSERT dbo.venta(numero_guia,cliente_id,vendedor_id,fecha_entrega,cantidad_docenas,origen,operacion_alta_id,version) OUTPUT INSERTED.id VALUES('970001',?,?,'2025-10-01',1,'NUEVA',?,0)",c1,seller,alta);
        jdbc.update("INSERT dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) VALUES(?,?,?,'INICIAL',50.01,'2025-10-01',1)",guia,c1,alta);
        jdbc.update("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) VALUES(?,?,?,1,40.01,'2025-11-10')",b,guia,op("APLICAR_CREDITO"));
        jdbc.update("UPDATE dbo.usuario SET activo=0 WHERE id=?",seller);
    }
    private Connection conexion() throws SQLException {
        var p=new Properties(); p.setProperty("user",sql.getUsername()); p.setProperty("password",sql.getPassword());
        return new ContainerOnlyDriver().connect(capability,p);
    }
    @AfterAll void cerrar() {
        try { if(context!=null) context.close(); }
        finally { if(sql!=null) { if(capability!=null) ContainerOnlyDriver.revoke(capability); sql.stop(); } }
    }
    private int id(String q,Object... args) { return jdbc.queryForObject(q,Integer.class,args); }
    private int usuario(String nombre,String rol,String hash) {
        return id("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,?,?,1,0,SYSUTCDATETIME())",nombre,nombre,hash,rol);
    }
    private int op(String tipo) {
        return id("INSERT dbo.operacion(actor_id,tipo,clave_idempotencia,huella_comando,motivo,registrado_en,recibo_json) OUTPUT INSERTED.id VALUES(?,?,?,CONVERT(binary(32),0),'fixture','2025-11-10T15:00:00','{}')",admin,tipo,UUID.randomUUID().toString());
    }
    private int cobranza(int cliente,int cobrador) {
        return id("INSERT dbo.cobranza(cliente_id,vendedor_id,operacion_id) OUTPUT INSERTED.id VALUES(?,?,?)",cliente,cobrador,op("REGISTRAR_COBRANZA"));
    }
    private int pago(int co,int posicion,String monto,String metodo,String fecha) {
        return id("INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago,referencia_externa) OUTPUT INSERTED.id VALUES(?,?,?,CONVERT(decimal(19,2),?),?,CONVERT(date,?),'ref-test')",co,posicion,UUID.randomUUID().toString(),monto,metodo,fecha);
    }
    private int revertir(int pago) {
        return id("INSERT dbo.reversion_pago(pago_id,operacion_id,fecha_efectiva) OUTPUT INSERTED.id VALUES(?,?,'2025-11-10')",pago,op("REVERTIR_PAGO"));
    }
    private HttpResponse<String> get(String ruta,String user) throws Exception {
        var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).GET();
        if(user!=null) req.header("Cookie",sesiones.cookie("http://127.0.0.1:"+port,user,secret));
        return http.send(req.build(),HttpResponse.BodyHandlers.ofString());
    }
    private JsonNode ok(String ruta) throws Exception {
        var r=get(ruta,"admin.fc"); assertEquals(200,r.statusCode(),r.body()); return json.readTree(r.body());
    }
    private void monto(String esperado,JsonNode valor) { assertEquals(0,new java.math.BigDecimal(esperado).compareTo(valor.decimalValue())); }
    private String grupos(String periodo,String tipo) { return "/api/admin/reportes/cobranzas/agrupaciones?"+periodo+"&agruparPor="+tipo; }
    @Test void formulasCreditoC4ReversionYF6A() throws Exception {
        var antes=filas();
        var oct=ok(ROOT+OCT); monto("280.12",oct.get("totales").get("bruto")); monto("0",oct.get("totales").get("reversiones"));
        assertEquals(4,oct.get("movimientos").get("totalElementos").asInt());
        var nov=ok(ROOT+NOV); monto("30.03",nov.get("totales").get("bruto")); monto("180.04",nov.get("totales").get("reversiones")); monto("-150.01",nov.get("totales").get("neto"));
        assertEquals(3,nov.get("movimientos").get("totalElementos").asInt());
        for(String periodo:List.of(OCT,NOV)) {
            var t=ok(ROOT+periodo).get("totales");
            var f=ok("/api/admin/reportes/resumen?"+periodo).get("cobranzasPeriodo");
            for(String k:List.of("bruto","reversiones","neto")) monto(t.get(k).asText(),f.get(k));
        }
        assertEquals(antes,filas());
    }
    private List<String> filas() {
        var result=new ArrayList<String>();
        for(String tabla:List.of("pago","cobranza","reversion_pago","aplicacion_pago","compensacion_aplicacion","venta","ajuste","operacion","historial_cambio"))
            result.add(jdbc.queryForObject("SELECT COALESCE((SELECT * FROM dbo."+tabla+" ORDER BY id FOR JSON PATH),'[]')",String.class));
        return result;
    }
    @Test void atribucionFiltrosInactivosYGrupos() throws Exception {
        var r=ok(ROOT+NOV+"&clienteId="+c1+"&metodoPago=EFECTIVO&cobradorId="+seller);
        monto("-150.01",r.get("totales").get("neto"));
        var e=r.get("movimientos").get("contenido").get(0);
        assertEquals("REVERSION_PAGO",e.get("tipo").asText()); assertEquals(a,e.get("pagoId").asInt());
        assertEquals(seller,e.get("cobrador").get("id").asInt()); assertEquals(admin,e.get("actor").get("id").asInt());
        assertEquals("ref-test",e.get("referenciaExterna").asText()); assertEquals("2025-10-10",e.get("fechaPagoOriginal").asText());
        monto("-150.01",e.get("importeNeto"));
        for(String tipo:List.of("METODO","COBRADOR")) {
            var g=ok(grupos(NOV,tipo)).get("grupos").get("contenido"); assertEquals(2,g.size());
            java.math.BigDecimal suma=java.math.BigDecimal.ZERO;
            for(var x:g) suma=suma.add(x.get("totales").get("neto").decimalValue());
            assertEquals(0,suma.compareTo(new java.math.BigDecimal("-150.01")));
        }
        var plin=ok(grupos(NOV,"METODO")+"&metodoPago=PLIN").get("grupos").get("contenido").get(0);
        monto("0",plin.get("totales").get("neto")); assertEquals(1,plin.get("totales").get("cantidadIngresos").asInt());
        for(String filtro:List.of("&clienteId=2147483647","&cobradorId=2147483647","&cobradorId="+other+"&clienteId="+c1))
            assertEquals(0,ok(ROOT+OCT+filtro).get("movimientos").get("totalElementos").asInt());
        assertEquals(0,ok(ROOT+"desde=2099-01-01&hasta=2099-01-01").get("movimientos").get("totalElementos").asInt());
    }
    @Test void paginasYDesempates() throws Exception {
        var todo=ok(ROOT+OCT).get("movimientos").get("contenido");
        var identidades=new HashSet<String>();
        for(int p=0;p<4;p++) {
            var r=ok(ROOT+OCT+"&size=1&page="+p); var m=r.get("movimientos");
            monto("280.12",r.get("totales").get("bruto")); assertEquals(4,m.get("totalPaginas").asInt());
            assertEquals(todo.get(p),m.get("contenido").get(0));
            identidades.add(m.get("contenido").get(0).get("tipo").asText()+m.get("contenido").get(0).get("referenciaId").asText());
        }
        assertEquals(4,identidades.size());
        assertEquals(0,ok(ROOT+OCT+"&page=100").get("movimientos").get("contenido").size());
        var g=ok(grupos(OCT,"METODO")+"&size=1&page=1"); monto("280.12",g.get("totales").get("bruto"));
        assertEquals("PLIN",g.get("grupos").get("contenido").get(0).get("metodoPago").asText());
    }
    @Test void seguridadYContrato() throws Exception {
        for(String ruta:List.of(ROOT+OCT,grupos(OCT,"METODO"))) {
            assertEquals(200,get(ruta,"admin.fc").statusCode()); assertEquals(403,get(ruta,"other.fc").statusCode());
            assertEquals(401,get(ruta,null).statusCode()); assertEquals(401,get(ruta,"seller.fc").statusCode());
        }
        for(String param:List.of("desde=x&hasta=2025-10-31",OCT+"&metodoPago=X",OCT+"&clienteId=0",OCT+"&cobradorId=-1",OCT+"&size=101",OCT+"&page=-1","desde=2025-10-01"))
            assertEquals(400,get(ROOT+param,"admin.fc").statusCode());
        assertEquals(400,get("/api/admin/reportes/cobranzas/agrupaciones?"+OCT,"admin.fc").statusCode());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("other.fc","",AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {
            var s=context.getBean(ReporteCobranzasService.class); var f=LocalDate.of(2025,10,1);
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->s.obtener(f,f,null,null,null,0,20));
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->s.agrupar(f,f,null,null,null,Agrupacion.METODO,0,20));
        } finally { SecurityContextHolder.clearContext(); }
    }
    @Test void integridadFueraDePaginaYTemporalidadC2() throws Exception {
        int operacion=jdbc.queryForObject("SELECT operacion_id FROM dbo.reversion_pago WHERE id=?",Integer.class,reverso);
        try {
            jdbc.update("UPDATE dbo.operacion SET tipo='APLICAR_CREDITO' WHERE id=?",operacion);
            assertEquals(500,get(ROOT+OCT+"&page=100","admin.fc").statusCode());
            assertEquals(200,get(ROOT+OCT+"&clienteId="+c2,"admin.fc").statusCode());
            assertEquals(500,get(grupos(NOV,"METODO"),"admin.fc").statusCode());
        } finally { jdbc.update("UPDATE dbo.operacion SET tipo='REVERTIR_PAGO' WHERE id=?",operacion); }
        try {
            jdbc.update("UPDATE dbo.reversion_pago SET fecha_efectiva='2025-09-01' WHERE id=?",reverso);
            assertEquals(500,get(ROOT+OCT,"admin.fc").statusCode());
        } finally { jdbc.update("UPDATE dbo.reversion_pago SET fecha_efectiva='2025-11-10' WHERE id=?",reverso); }
    }
    @Test void snapshotConCommitIntermedio() throws Exception {
        var ds=context.getBean(DataSource.class);
        var repo=new ReporteCobranzasRepository(ds) {
            @Override public List<Fila> eventos(LocalDate desde,LocalDate hasta,Integer cliente,com.lionsun.cobranzas.entity.MetodoPago metodo,Integer cobrador,long salto,int size) {
                try(var cn=conexion();var st=cn.prepareStatement("UPDATE dbo.pago SET monto=105.02 WHERE id=?")) {
                    st.setInt(1,b); assertEquals(1,st.executeUpdate());
                } catch(SQLException e) { throw new IllegalStateException(e); }
                return super.eventos(desde,hasta,cliente,metodo,cobrador,salto,size);
            }
        };
        try {
            var s=new ReporteCobranzasServiceImpl(repo,context.getBean(PlatformTransactionManager.class),Clock.systemUTC());
            var r=s.obtener(LocalDate.of(2025,10,1),LocalDate.of(2025,10,31),null,null,null,0,20);
            assertEquals(new java.math.BigDecimal("280.12"),r.totales().bruto());
            assertEquals(new java.math.BigDecimal("100.02"),r.movimientos().contenido().stream().filter(e->e.pagoId().equals(b)).findFirst().orElseThrow().montoOriginal());
            monto("285.12",ok(ROOT+OCT).get("totales").get("bruto"));
        } finally { jdbc.update("UPDATE dbo.pago SET monto=100.02 WHERE id=?",b); }
        try(var cn=ds.getConnection()) { assertEquals(Connection.TRANSACTION_READ_COMMITTED,cn.getTransactionIsolation()); }
    }
    @Test void csvFiltradoOriginalesReversionesPermisosYSinEscrituras() throws Exception {
        String ruta="/api/admin/reportes/cobranzas/exportacion?";
        var antes=filas();
        var original=get(ruta+OCT+"&clienteId="+c1+"&metodoPago=EFECTIVO&cobradorId="+seller,"admin.fc");
        assertEquals(200,original.statusCode()); assertEquals("1",original.headers().firstValue("X-Export-Rows").orElseThrow());
        assertTrue(original.body().contains(";INGRESO_PAGO;")); assertTrue(original.body().contains(";150.01;150.01;"));
        var reversion=get(ruta+NOV+"&clienteId="+c1+"&metodoPago=EFECTIVO&cobradorId="+seller,"admin.fc");
        assertEquals(200,reversion.statusCode()); assertEquals("1",reversion.headers().firstValue("X-Export-Rows").orElseThrow());
        assertTrue(reversion.body().contains(";REVERSION_PAGO;")); assertTrue(reversion.body().contains(";150.01;-150.01;"));
        for(String user:List.of("lector.fc","other.fc"))assertEquals(403,get(ruta+OCT,user).statusCode());
        assertEquals(401,get(ruta+OCT,null).statusCode());
        for(String filtro:List.of("desde=x&hasta=2025-10-31",OCT+"&clienteId=0",OCT+"&metodoPago=X",OCT+"&cobradorId=-1","desde=2025-10-10&hasta=2025-10-01"))
            assertEquals(400,get(ruta+filtro,"admin.fc").statusCode());
        var vacio=get(ruta+OCT+"&clienteId=2147483647","admin.fc"); assertEquals(200,vacio.statusCode());
        assertEquals("0",vacio.headers().firstValue("X-Export-Rows").orElseThrow()); assertEquals(1,vacio.body().lines().count());
        assertEquals(antes,filas());
    }
    @Test void csvMilPermitidasMilUnaRechazadasSinArchivoParcial() throws Exception {
        int c=id("INSERT dbo.cliente(nombre,activo,version,creado_en) OUTPUT INSERTED.id VALUES('FICTICIO limite CSV',1,0,SYSUTCDATETIME())");
        int co=cobranza(c,admin); int operacion=jdbc.queryForObject("SELECT operacion_id FROM dbo.cobranza WHERE id=?",Integer.class,co);
        try {
            jdbc.update("""
                WITH digitos AS (SELECT n FROM (VALUES(0),(1),(2),(3),(4),(5),(6),(7),(8),(9)) d(n)),
                numeros AS (SELECT ROW_NUMBER() OVER (ORDER BY a.n,b.n,c.n) n FROM digitos a CROSS JOIN digitos b CROSS JOIN digitos c)
                INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago)
                SELECT ?,n,CONCAT('CSV-LIMITE-',?,'-',n),0.01,'EFECTIVO','2025-10-10' FROM numeros
                """,co,co);
            assertEquals(1000,jdbc.queryForObject("SELECT COUNT(*) FROM dbo.pago WHERE cobranza_id=?",Integer.class,co));
            String ruta="/api/admin/reportes/cobranzas/exportacion?"+OCT+"&clienteId="+c;
            var antes=filas(); var permitido=get(ruta,"admin.fc"); assertEquals(200,permitido.statusCode());
            assertEquals("1000",permitido.headers().firstValue("X-Export-Rows").orElseThrow()); assertEquals(1001,permitido.body().lines().count());
            assertEquals(antes,filas());
            pago(co,1001,"0.01","EFECTIVO","2025-10-10"); antes=filas();
            var rechazado=get(ruta,"admin.fc"); assertEquals(422,rechazado.statusCode());
            assertTrue(rechazado.headers().firstValue("Content-Disposition").isEmpty());
            assertFalse(rechazado.body().startsWith("\uFEFFFecha efectiva;")); assertEquals(antes,filas());
        } finally {
            jdbc.update("DELETE dbo.pago WHERE cobranza_id=?",co); jdbc.update("DELETE dbo.cobranza WHERE id=?",co);
            jdbc.update("DELETE dbo.operacion WHERE id=?",operacion); jdbc.update("DELETE dbo.cliente WHERE id=?",c);
        }
    }
    @Test void csvSnapshotConCommitIntermedioConservaImportesYLiberaConexion() throws Exception {
        var ds=context.getBean(DataSource.class);
        var repo=new ReporteCobranzasRepository(ds) {
            @Override public List<Fila> eventos(LocalDate desde,LocalDate hasta,Integer cliente,com.lionsun.cobranzas.entity.MetodoPago metodo,Integer cobrador,long salto,int size) {
                try(var cn=conexion();var st=cn.prepareStatement("UPDATE dbo.pago SET monto=105.02 WHERE id=?")) {
                    st.setInt(1,b); assertEquals(1,st.executeUpdate());
                } catch(SQLException e) { throw new IllegalStateException(e); }
                return super.eventos(desde,hasta,cliente,metodo,cobrador,salto,size);
            }
        };
        try {
            var servicio=new ReporteCobranzasServiceImpl(repo,context.getBean(PlatformTransactionManager.class),Clock.systemUTC());
            var csv=servicio.exportar(LocalDate.of(2025,10,1),LocalDate.of(2025,10,31),null,null,null);
            assertEquals(4,csv.filas()); var texto=new String(csv.contenido(),StandardCharsets.UTF_8);
            assertTrue(texto.contains(";100.02;100.02;")); assertFalse(texto.contains(";105.02;105.02;"));
            monto("285.12",ok(ROOT+OCT).get("totales").get("bruto"));
        } finally { jdbc.update("UPDATE dbo.pago SET monto=100.02 WHERE id=?",b); }
        try(var cn=ds.getConnection()) { assertEquals(Connection.TRANSACTION_READ_COMMITTED,cn.getTransactionIsolation()); }
    }
}
