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
class MovimientosGuiasClienteIT {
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
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-f6e-container", props));
        }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        String hash=context.getBean(PasswordEncoder.class).encode(secret);
        admin=usuario("admin.fe","ADMINISTRADOR",hash); seller=usuario("seller.fe","VENDEDOR",hash);
        int inactivo=usuario("inactive.fe","ADMINISTRADOR",hash); jdbc.update("UPDATE dbo.usuario SET activo=0 WHERE id=?",inactivo);
        c1=cliente("Historico",false); c2=cliente("Otro",true); vacio=cliente("Vacio",true);
        a=guia("000123",c1,"100.00"); opCargo=op("CORREGIR_IMPORTE_GUIA","Cargo real");
        ajCargo=ajuste(a,c1,"CORRECCION_CARGO","25.00",opCargo,1);
        ajuste(a,c1,"CORRECCION_ABONO","5.00",op("CORREGIR_IMPORTE_GUIA","Abono real"),1);
        int anula=op("ANULAR_GUIA","Anulacion real"); ajuste(a,c1,"ANULACION","120.00",anula,1);
        jdbc.update("UPDATE dbo.venta SET operacion_anulacion_id=? WHERE id=?",anula,a);
        b=guia("000124",c1,"80.00");
        int cobro=op("REGISTRAR_COBRANZA",null);
        int co=id("INSERT dbo.cobranza(cliente_id,vendedor_id,operacion_id) OUTPUT INSERTED.id VALUES(?,?,?)",c1,seller,cobro);
        int pago=id("INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago) OUTPUT INSERTED.id VALUES(?,1,?,80,'EFECTIVO','2026-01-01')",co,UUID.randomUUID().toString());
        jdbc.update("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) VALUES(?,?,?,1,80,'2026-11-23')",pago,b,cobro);
        c=guia("000125",c1,"10.00"); int conjunto=op("CORREGIR_IMPORTE_GUIA","Dos secuencias");
        ajuste(c,c1,"CORRECCION_CARGO","2.00",conjunto,1); ajuste(c,c1,"CORRECCION_CARGO","3.00",conjunto,2);
        guia("000126",c2,"99.00"); op("APLICAR_CREDITO","Sin ingreso"); op("CORREGIR_GUIA_BASICA","Sin ajuste");
        // Auditorías adicionales no deben multiplicar filas del historial de Ajuste.
        for(int i=0;i<2;i++) jdbc.update("INSERT dbo.historial_cambio(operacion_id,venta_id,despues_json) VALUES(?,?,'{}')",opCargo,a);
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
    private String ruta(int cliente) { return "/api/admin/clientes/"+cliente+"/movimientos-guias"; }
    private HttpResponse<String> get(String ruta,String user) throws Exception {
        var r=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).GET();
        if(user!=null) r.header("Cookie",sesiones.cookie("http://127.0.0.1:"+port,user,secret));
        return http.send(r.build(),HttpResponse.BodyHandlers.ofString());
    }
    private JsonNode ok(String r) throws Exception { var respuesta=get(r,"admin.fe"); assertEquals(200,respuesta.statusCode(),respuesta.body()); return json.readTree(respuesta.body()); }
    private void monto(String n,JsonNode v) { assertEquals(0,new java.math.BigDecimal(n).compareTo(v.decimalValue())); }
    private List<String> filas() {
        var resultado=new ArrayList<String>();
        for(String tabla:List.of("cliente","usuario","venta","ajuste","pago","cobranza","aplicacion_pago","compensacion_aplicacion","reversion_pago","operacion","historial_cambio"))
            resultado.add(jdbc.queryForObject("SELECT COALESCE((SELECT * FROM dbo."+tabla+" ORDER BY id FOR JSON PATH),'[]')",String.class));
        return resultado;
    }
    @Test void cuatroTiposTrazabilidadYGetSinEscrituras() throws Exception {
        var antes=filas(); var r=ok(ruta(c1)+"?guiaId="+a); var m=r.get("movimientos");
        assertEquals(4,m.get("totalElementos").asInt()); String[] tipos={"ANULACION","CORRECCION_ABONO","CORRECCION_CARGO","INICIAL"};
        String[] valores={"-120.00","-5.00","25.00","100.00"};
        for(int i=0;i<4;i++) {
            var f=m.get("contenido").get(i); assertEquals(tipos[i],f.get("tipo").asText()); monto(valores[i],f.get("variacionObligacion"));
            assertTrue(f.get("monto").decimalValue().signum()>0); assertEquals("000123",f.get("numeroGuia").asText());
            assertEquals(seller,f.get("actor").get("id").asInt()); assertEquals("seller.fe",f.get("actor").get("nombre").asText());
            assertEquals("2026-11-23T15:00:00Z",f.get("registradoEn").asText());
            assertFalse(f.has("recibo")); assertFalse(f.has("clave")); assertFalse(f.has("huella"));
        }
        var cargo=m.get("contenido").get(2); assertEquals(opCargo,cargo.get("operacionId").asInt()); assertEquals("Cargo real",cargo.get("motivo").asText());
        assertEquals("CORREGIR_IMPORTE_GUIA",cargo.get("tipoOperacion").asText());
        var inicial=m.get("contenido").get(3); assertTrue(inicial.get("motivo").isNull()); assertEquals("2026-01-01",inicial.get("fechaEfectiva").asText());
        assertEquals(1,ok(ruta(c1)+"?guiaId="+b).get("movimientos").get("totalElementos").asInt()); // Guía totalmente pagada.
        assertEquals(8,ok(ruta(c1)).get("movimientos").get("totalElementos").asInt()); // No incluye dinero/auditorías.
        assertEquals(antes,filas());
    }
    @Test void filtrosPaginasYEmpates() throws Exception {
        var todo=ok(ruta(c1)).get("movimientos"); assertEquals(8,todo.get("totalElementos").asInt());
        assertEquals(2,todo.get("contenido").get(0).get("secuencia").asInt());
        assertEquals(1,todo.get("contenido").get(1).get("secuencia").asInt());
        Set<Integer> ids=new HashSet<>();
        for(int p=0;p<4;p++) {
            var m=ok(ruta(c1)+"?page="+p+"&size=2").get("movimientos"); assertEquals(8,m.get("totalElementos").asInt()); assertEquals(4,m.get("totalPaginas").asInt());
            for(int i=0;i<2;i++) { assertEquals(todo.get("contenido").get(p*2+i),m.get("contenido").get(i)); ids.add(m.get("contenido").get(i).get("ajusteId").asInt()); }
        }
        assertEquals(8,ids.size()); var fuera=ok(ruta(c1)+"?page=100").get("movimientos"); assertEquals(0,fuera.get("contenido").size()); assertEquals(8,fuera.get("totalElementos").asInt());
        for(String r:List.of(ruta(vacio),ruta(c2)+"?guiaId="+a,ruta(c1)+"?guiaId=2147483647")) assertEquals(0,ok(r).get("movimientos").get("totalElementos").asInt());
    }
    @Test void seguridadHttpServicioYParametros() throws Exception {
        assertEquals(403,get(ruta(c1),"seller.fe").statusCode()); assertEquals(401,get(ruta(c1),null).statusCode()); assertEquals(401,get(ruta(c1),"inactive.fe").statusCode());
        assertEquals(404,get(ruta(2147483647),"admin.fe").statusCode());
        for(String r:List.of(ruta(0),ruta(-1),ruta(c1)+"?guiaId=0",ruta(c1)+"?size=101",ruta(c1)+"?size=0",ruta(c1)+"?page=-1")) assertEquals(400,get(r,"admin.fe").statusCode());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("seller.fe","",AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try { assertThrows(org.springframework.security.access.AccessDeniedException.class,()->context.getBean(MovimientosGuiasClienteService.class).listar(c1,null,0,20)); }
        finally { SecurityContextHolder.clearContext(); }
    }
    @Test void integridadFueraDePaginaYCierre() throws Exception {
        try {
            jdbc.update("UPDATE dbo.operacion SET tipo='CORREGIR_GUIA_BASICA' WHERE id=?",opCargo);
            assertEquals(500,get(ruta(c1)+"?page=100","admin.fe").statusCode()); assertEquals(200,get(ruta(c1)+"?guiaId="+b,"admin.fe").statusCode());
        } finally { jdbc.update("UPDATE dbo.operacion SET tipo='CORREGIR_IMPORTE_GUIA' WHERE id=?",opCargo); }
        try {
            jdbc.update("UPDATE dbo.ajuste SET cliente_id=? WHERE id=?",c2,ajCargo);
            assertEquals(500,get(ruta(c1),"admin.fe").statusCode());
        } finally { jdbc.update("UPDATE dbo.ajuste SET cliente_id=? WHERE id=?",c1,ajCargo); }
        int referencia=jdbc.queryForObject("SELECT operacion_anulacion_id FROM dbo.venta WHERE id=?",Integer.class,a);
        try {
            jdbc.update("UPDATE dbo.venta SET operacion_anulacion_id=NULL WHERE id=?",a);
            assertEquals(500,get(ruta(c1)+"?guiaId="+a,"admin.fe").statusCode());
        } finally { jdbc.update("UPDATE dbo.venta SET operacion_anulacion_id=? WHERE id=?",referencia,a); }
    }
    @Test void snapshotMetadatosYRestauracion() throws Exception {
        var ds=context.getBean(DataSource.class);
        var repo=new MovimientosGuiasClienteRepository(ds) {
            @Override public List<Fila> movimientos(Integer cliente,Integer guia,long salto,int size) {
                try(var cn=conexion();var st=cn.prepareStatement("UPDATE dbo.operacion SET motivo='Cambio confirmado' WHERE id=?")) { st.setInt(1,opCargo); assertEquals(1,st.executeUpdate()); }
                catch(SQLException e) { throw new IllegalStateException(e); }
                return super.movimientos(cliente,guia,salto,size);
            }
        };
        try {
            var s=new MovimientosGuiasClienteServiceImpl(repo,context.getBean(PlatformTransactionManager.class),Clock.systemUTC());
            var r=s.listar(c1,a,0,20); assertEquals(4,r.movimientos().totalElementos());
            assertEquals("Cargo real",r.movimientos().contenido().stream().filter(f->f.ajusteId().equals(ajCargo)).findFirst().orElseThrow().motivo());
            assertEquals("Cambio confirmado",ok(ruta(c1)+"?guiaId="+a).get("movimientos").get("contenido").get(2).get("motivo").asText());
        } finally { jdbc.update("UPDATE dbo.operacion SET motivo='Cargo real' WHERE id=?",opCargo); }
        try(var cn=ds.getConnection()) { assertEquals(Connection.TRANSACTION_READ_COMMITTED,cn.getTransactionIsolation()); }
    }
}
