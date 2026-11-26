package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.*;
import com.lionsun.operaciones.repository.ReporteDeudoresRepository;
import com.lionsun.operaciones.service.ReporteDeudoresService;
import com.lionsun.operaciones.service.impl.ReporteDeudoresServiceImpl;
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
class ReporteDeudoresIT {
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext context;
    private String capability;
    private final String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String secret = "Ls!" + UUID.randomUUID() + "x9";
    private final HttpClient http = HttpClient.newHttpClient();
    private final com.lionsun.testsupport.SesionesPrueba sesiones = new com.lionsun.testsupport.SesionesPrueba();
    private final JsonMapper json = JsonMapper.builder().build();
    private JdbcTemplate jdbc;
    private int port, admin, seller, c1, c2, c3, c4, c5, fuente, guiaParcial; private final LocalDate fecha=LocalDate.of(2026,11,23); private final List<Integer> limites=new ArrayList<>();
    private static final String OCT = "desde=2025-10-01&hasta=2025-10-31";
    private static final String NOV = "desde=2025-11-01&hasta=2025-11-30";
    private static final String ROOT = "/api/admin/reportes/deudores?";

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
            generic.registerBean("relojF6d",org.springframework.beans.factory.config.BeanPostProcessor.class,()->new org.springframework.beans.factory.config.BeanPostProcessor() { @Override public Object postProcessAfterInitialization(Object bean,String nombre) { return nombre.equals("applicationClock")?Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"),ZoneOffset.UTC):bean; } });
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
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-f6d-container", props));
        }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        String hash=context.getBean(PasswordEncoder.class).encode(secret);
        admin=usuario("admin.fd","ADMINISTRADOR",hash); seller=usuario("seller.fd","VENDEDOR",hash);
        c1=cliente("Limites",false); c2=cliente("Parcial",true); c3=cliente("Pagado",true); c4=cliente("Anulado",true); c5=cliente("Revertido",true);
        for(int dia:new int[]{0,30,31,60,61,90,91}) limites.add(guia(c1,dia,"10.01"));
        guiaParcial=guia(c2,40,"100.00"); ajuste(guiaParcial,c2,"CORRECCION_CARGO","10.00",op("CORREGIR_IMPORTE_GUIA"));
        ajuste(guiaParcial,c2,"CORRECCION_ABONO","5.00",op("CORREGIR_IMPORTE_GUIA"));
        fuente=pago(c2,"70.00",fecha.minusDays(2)); aplicar(fuente,guiaParcial,"40.00","REGISTRAR_COBRANZA"); aplicar(fuente,guiaParcial,"10.00","APLICAR_CREDITO");
        int saldada=guia(c3,20,"50.00"); aplicar(pago(c3,"70.00",fecha.minusDays(1)),saldada,"50.00","REGISTRAR_COBRANZA");
        int anulada=guia(c4,100,"80.00"); int pa=pago(c4,"100.00",fecha.minusDays(2)); int app=aplicar(pa,anulada,"80.00","REGISTRAR_COBRANZA");
        int anula=op("ANULAR_GUIA"); ajuste(anulada,c4,"ANULACION","80.00",anula);
        jdbc.update("UPDATE dbo.venta SET operacion_anulacion_id=? WHERE id=?",anula,anulada); compensar(app,"80.00",anula);
        int reabierta=guia(c5,120,"100.00"); int pr=pago(c5,"120.00",fecha.minusDays(1)); int ar=aplicar(pr,reabierta,"100.00","REGISTRAR_COBRANZA");
        int rev=op("REVERTIR_PAGO"); jdbc.update("INSERT dbo.reversion_pago(pago_id,operacion_id,fecha_efectiva) VALUES(?,?,?)",pr,rev,fecha); compensar(ar,"100.00",rev);
        pago(c5,"5.00",fecha.minusDays(1));
    }
    private Connection conexion() throws SQLException {
        var p=new Properties(); p.setProperty("user",sql.getUsername()); p.setProperty("password",sql.getPassword());
        return new ContainerOnlyDriver().connect(capability,p);
    }
    @AfterAll void cerrar() { try { if(context!=null) context.close(); } finally { if(sql!=null) { if(capability!=null) ContainerOnlyDriver.revoke(capability); sql.stop(); } } }
    private int id(String q,Object... args) { return jdbc.queryForObject(q,Integer.class,args); }
    private int usuario(String n,String rol,String hash) { return id("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,?,?,1,0,SYSUTCDATETIME())",n,n,hash,rol); }
    private int cliente(String nombre,boolean activo) { return id("INSERT dbo.cliente(nombre,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,0,SYSUTCDATETIME())",nombre,activo); }
    private int op(String tipo) { return id("INSERT dbo.operacion(actor_id,tipo,clave_idempotencia,huella_comando,motivo,registrado_en,recibo_json) OUTPUT INSERTED.id VALUES(?,?,?,CONVERT(binary(32),0),'fixture',SYSUTCDATETIME(),'{}')",admin,tipo,UUID.randomUUID().toString()); }
    private int guia(int cliente,int dias,String monto) {
        int alta=op("REGISTRAR_GUIA"); String numero=String.format(java.util.Locale.ROOT,"%06d",970000+alta);
        int g=id("INSERT dbo.venta(numero_guia,cliente_id,vendedor_id,fecha_entrega,cantidad_docenas,origen,operacion_alta_id,version) OUTPUT INSERTED.id VALUES(?,?,?,?,1,'NUEVA',?,0)",numero,cliente,seller,fecha.minusDays(dias),alta);
        ajuste(g,cliente,"INICIAL",monto,alta); return g;
    }
    private void ajuste(int guia,int cliente,String tipo,String monto,int op) {
        jdbc.update("INSERT dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) VALUES(?,?,?,?,CONVERT(decimal(19,2),?),?,1)",guia,cliente,op,tipo,monto,fecha.minusDays(130));
    }
    private int pago(int cliente,String monto,LocalDate dia) {
        int co=id("INSERT dbo.cobranza(cliente_id,vendedor_id,operacion_id) OUTPUT INSERTED.id VALUES(?,?,?)",cliente,seller,op("REGISTRAR_COBRANZA"));
        return id("INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago) OUTPUT INSERTED.id VALUES(?,1,?,CONVERT(decimal(19,2),?),'EFECTIVO',?)",co,UUID.randomUUID().toString(),monto,dia);
    }
    private int aplicar(int pago,int guia,String monto,String tipo) {
        return id("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) OUTPUT INSERTED.id VALUES(?,?,?,1,CONVERT(decimal(19,2),?),?)",pago,guia,op(tipo),monto,fecha);
    }
    private void compensar(int app,String monto,int op) { jdbc.update("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES(?,?,CONVERT(decimal(19,2),?),?)",app,op,monto,fecha); }
    private HttpResponse<String> get(String ruta,String user) throws Exception {
        var r=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).GET();
        if(user!=null) r.header("Cookie",sesiones.cookie("http://127.0.0.1:"+port,user,secret));
        return http.send(r.build(),HttpResponse.BodyHandlers.ofString());
    }
    private JsonNode ok(String ruta) throws Exception { var r=get(ruta,"admin.fd"); assertEquals(200,r.statusCode(),r.body()); return json.readTree(r.body()); }
    private void monto(String n,JsonNode valor) { assertEquals(0,new java.math.BigDecimal(n).compareTo(valor.decimalValue())); }
    private String detalle(int c) { return "/api/admin/reportes/deudores/"+c+"/guias"; }
    private static final String LISTA="/api/admin/reportes/deudores";
    private List<String> filas() {
        var lista=new ArrayList<String>();
        for(String tabla:List.of("venta","ajuste","pago","aplicacion_pago","compensacion_aplicacion","reversion_pago","operacion","historial_cambio"))
            lista.add(jdbc.queryForObject("SELECT COALESCE((SELECT * FROM dbo."+tabla+" ORDER BY id FOR JSON PATH),'[]')",String.class));
        return lista;
    }
    @Test void finanzasConciliacionYGetSinEscrituras() throws Exception {
        var antes=filas(); var r=ok(LISTA); var t=r.get("totales");
        monto("225.07",t.get("deudaPendienteTotal")); monto("25.00",t.get("creditoDisponibleClientesDeudores"));
        assertEquals(3,t.get("cantidadClientesDeudores").asInt()); assertEquals(9,t.get("cantidadGuiasPendientes").asInt());
        var f=ok("/api/admin/reportes/resumen?desde=2026-01-01&hasta=2026-11-23").get("saldosActuales");
        monto("225.07",f.get("deudaTotal")); monto("145.00",f.get("creditoDisponible"));
        var viejo=ok("/api/clientes/deudores"); assertEquals(3,viejo.get("content").size());
        var parcial=ok(detalle(c2)).get("resumenCliente"); monto("55.00",parcial.get("deudaPendienteTotal")); monto("20.00",parcial.get("creditoDisponible"));
        monto("20.00",ok("/api/clientes/"+c2+"/credito").get("creditoDisponibleTotal"));
        monto("55.00",ok("/api/clientes/"+c2+"/estado-cuenta").get("deudaPendienteTotal"));
        for(int c:List.of(c3,c4)) { var d=ok(detalle(c)); assertEquals(0,d.get("guias").get("totalElementos").asInt()); monto(c==c3?"20":"100",d.get("resumenCliente").get("creditoDisponible")); }
        var ultimo=ok(detalle(c5)).get("resumenCliente").get("ultimoPagoReal");
        assertEquals("2026-11-22",ultimo.get("fechaPago").asText()); assertEquals(2,ultimo.get("cantidadPagosEnFecha").asInt()); assertEquals(1,ultimo.get("cantidadRevertidosEnFecha").asInt());
        assertEquals(antes,filas());
    }
    @Test void limitesTramosFechaCorregida() throws Exception {
        var d=ok(detalle(c1)); var c=d.get("resumenCliente"); assertFalse(c.get("activo").asBoolean()); assertTrue(c.get("ultimoPagoReal").isNull());
        assertEquals(91,c.get("diasAntiguedadMaxima").asInt()); assertEquals("2026-11-23",d.get("fechaConsulta").asText());
        var guias=d.get("guias").get("contenido"); int[] dias={91,90,61,60,31,30,0};
        String[] tramos={"MAS_90","DIAS_61_90","DIAS_61_90","DIAS_31_60","DIAS_31_60","DIAS_0_30","DIAS_0_30"};
        for(int i=0;i<7;i++) { assertEquals(dias[i],guias.get(i).get("diasAntiguedad").asInt()); assertEquals(tramos[i],guias.get(i).get("tramo").asText()); }
        for(int i=0;i<4;i++) monto(i==3?"10.01":"20.02",c.get("tramos").get(i).get("importePendiente"));
        try {
            jdbc.update("UPDATE dbo.venta SET fecha_entrega=? WHERE id=?",fecha.minusDays(100),limites.get(0));
            assertEquals(100,ok(detalle(c1)).get("resumenCliente").get("diasAntiguedadMaxima").asInt());
        } finally { jdbc.update("UPDATE dbo.venta SET fecha_entrega=? WHERE id=?",fecha,limites.get(0)); }
    }
    @Test void ordenFiltrosPaginacionYVacios() throws Exception {
        var r=ok(LISTA); assertEquals(c5,r.get("clientes").get("contenido").get(0).get("clienteId").asInt());
        assertEquals(c1,r.get("clientes").get("contenido").get(1).get("clienteId").asInt());
        for(int p=0;p<3;p++) { var pagina=ok(LISTA+"?size=1&page="+p); monto("225.07",pagina.get("totales").get("deudaPendienteTotal")); assertEquals(r.get("clientes").get("contenido").get(p),pagina.get("clientes").get("contenido").get(0)); }
        assertEquals(c5,ok(LISTA+"?orden=DEUDA").get("clientes").get("contenido").get(0).get("clienteId").asInt());
        monto("55.00",ok(LISTA+"?clienteId="+c2).get("totales").get("deudaPendienteTotal"));
        assertEquals(0,ok(LISTA+"?page=100").get("clientes").get("contenido").size());
        assertEquals(0,ok(LISTA+"?clienteId=2147483647").get("clientes").get("totalElementos").asInt());
        assertEquals(404,get(detalle(2147483647),"admin.fd").statusCode());
        var paginas=new HashSet<Integer>(); for(int p=0;p<7;p++) paginas.add(ok(detalle(c1)+"?size=1&page="+p).get("guias").get("contenido").get(0).get("id").asInt());
        assertEquals(7,paginas.size());
    }
    @Test void seguridadHttpServicioYParametros() throws Exception {
        for(String ruta:List.of(LISTA,detalle(c1))) { assertEquals(200,get(ruta,"admin.fd").statusCode()); assertEquals(403,get(ruta,"seller.fd").statusCode()); assertEquals(401,get(ruta,null).statusCode()); }
        for(String ruta:List.of(LISTA+"?clienteId=0",LISTA+"?orden=X",LISTA+"?page=-1",detalle(0),detalle(c1)+"?size=101")) assertEquals(400,get(ruta,"admin.fd").statusCode());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("seller.fd","",AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try { var s=context.getBean(ReporteDeudoresService.class); assertThrows(org.springframework.security.access.AccessDeniedException.class,()->s.listar(null,Orden.ANTIGUEDAD,0,20)); assertThrows(org.springframework.security.access.AccessDeniedException.class,()->s.guias(c1,0,20)); }
        finally { SecurityContextHolder.clearContext(); }
    }
    @Test void integridadFueraDePaginaYNoDeudores() throws Exception {
        try {
            jdbc.update("UPDATE dbo.venta SET fecha_entrega=? WHERE id=?",fecha.plusDays(1),limites.get(0));
            assertEquals(500,get(LISTA+"?page=100","admin.fd").statusCode()); assertEquals(500,get(detalle(c1)+"?page=100","admin.fd").statusCode());
            assertEquals(200,get(LISTA+"?clienteId="+c2,"admin.fd").statusCode());
        } finally { jdbc.update("UPDATE dbo.venta SET fecha_entrega=? WHERE id=?",fecha,limites.get(0)); }
        try {
            jdbc.update("UPDATE dbo.compensacion_aplicacion SET monto=81 WHERE monto=80");
            assertEquals(500,get(LISTA,"admin.fd").statusCode()); assertEquals(500,get(detalle(c4),"admin.fd").statusCode());
        } finally { jdbc.update("UPDATE dbo.compensacion_aplicacion SET monto=80 WHERE monto=81"); }
    }
    @Test void snapshotTotalesYPagina() throws Exception {
        var ds=context.getBean(DataSource.class);
        var repo=new ReporteDeudoresRepository(ds) {
            @Override public List<ClienteDeudor> clientes(Integer cliente,LocalDate dia,Orden orden,long salto,int size) {
                try(var cn=conexion();var st=cn.prepareStatement("UPDATE dbo.ajuste SET monto=105 WHERE venta_id=? AND tipo='INICIAL'")) { st.setInt(1,guiaParcial); assertEquals(1,st.executeUpdate()); }
                catch(SQLException e) { throw new IllegalStateException(e); }
                return super.clientes(cliente,dia,orden,salto,size);
            }
        };
        try {
            var s=new ReporteDeudoresServiceImpl(repo,context.getBean(PlatformTransactionManager.class),Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"),ZoneOffset.UTC));
            var r=s.listar(null,Orden.ANTIGUEDAD,0,20); assertEquals(new java.math.BigDecimal("225.07"),r.totales().deudaPendienteTotal());
            assertEquals(new java.math.BigDecimal("55.00"),r.clientes().contenido().stream().filter(c->c.clienteId().equals(c2)).findFirst().orElseThrow().deudaPendienteTotal());
            monto("230.07",ok(LISTA).get("totales").get("deudaPendienteTotal"));
        } finally { jdbc.update("UPDATE dbo.ajuste SET monto=100 WHERE venta_id=? AND tipo='INICIAL'",guiaParcial); }
        try(var cn=ds.getConnection()) { assertEquals(Connection.TRANSACTION_READ_COMMITTED,cn.getTransactionIsolation()); }
    }
}
