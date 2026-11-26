package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.operaciones.dto.ReporteVentasResponse.*;
import com.lionsun.operaciones.repository.ReporteVentasRepository;
import com.lionsun.operaciones.service.ReporteVentasService;
import com.lionsun.operaciones.service.impl.ReporteVentasServiceImpl;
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
class ReporteVentasIT {
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext context;
    private String capability;
    private final String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String secret = "Ls!" + UUID.randomUUID() + "x9";
    private final HttpClient http = HttpClient.newHttpClient();
    private final com.lionsun.testsupport.SesionesPrueba sesiones = new com.lionsun.testsupport.SesionesPrueba();
    private final JsonMapper json = JsonMapper.builder().build();
    private JdbcTemplate jdbc;
    private int port, admin, seller, other, c1, c2, c3, a, b, c, d, cargo, fuera;
    private static final String OCT = "desde=2025-10-01&hasta=2025-10-31";
    private static final String NOV = "desde=2025-11-01&hasta=2025-11-30";
    private static final String ROOT = "/api/admin/reportes/ventas?";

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
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("owned-f6b-container", props));
        }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        String hash = context.getBean(PasswordEncoder.class).encode(secret);
        admin = usuario("admin.f6b", "ADMINISTRADOR", hash, true);
        seller = usuario("seller.f6b", "VENDEDOR", hash, true);
        other = usuario("other.f6b", "VENDEDOR", hash, true);
        usuario("inactive.f6b", "ADMINISTRADOR", hash, false);
        c1 = cliente("Uno", true); c2 = cliente("Dos", false); c3 = cliente("Cero neto", true);
        a = guia("960001", c1, seller, "2025-10-10", "100.01");
        ajuste(a, c1, "CORRECCION_ABONO", "20.01", "2025-11-10");
        anular(a, c1, "80.00", "2025-12-10");
        b = guia("960002", c1, seller, "2025-10-10", "50.02");
        cargo = ajuste(b, c1, "CORRECCION_CARGO", "10.01", "2025-11-10");
        c = guia("960003", c1, seller, "2025-10-10", "40.03");
        jdbc.update("UPDATE dbo.venta SET fecha_entrega='2025-11-15' WHERE id=?", c);
        d = guia("960004", c2, other, "2025-10-10", "20.04");
        int cobro = operacion("REGISTRAR_COBRANZA");
        int cobranza = id("INSERT dbo.cobranza(cliente_id,vendedor_id,operacion_id) OUTPUT INSERTED.id VALUES(?,?,?)", c2, other, cobro);
        int pago = id("INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago) OUTPUT INSERTED.id VALUES(?,1,?,'20.04','EFECTIVO','2025-10-10')",
                cobranza, UUID.randomUUID().toString());
        jdbc.update("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) VALUES(?,?,?,1,'20.04','2025-10-10')", pago, d, cobro);
        int cero = guia("960005", c3, admin, "2025-11-10", "30.05");
        anular(cero, c3, "30.05", "2025-11-10");
        // Guía incompleta deliberada fuera de ambos conjuntos: nunca se oculta si participa.
        fuera = venta("960006", c1, seller, "2025-01-01");
    }
    private Connection conexion() throws SQLException {
        var props = new Properties(); props.setProperty("user", sql.getUsername()); props.setProperty("password", sql.getPassword());
        return new ContainerOnlyDriver().connect(capability, props);
    }
    @AfterAll void cerrar() {
        try { if (context != null) context.close(); }
        finally { if (sql != null) { if (capability != null) ContainerOnlyDriver.revoke(capability); sql.stop(); } }
    }
    private int id(String sqlText, Object... args) { return jdbc.queryForObject(sqlText, Integer.class, args); }
    private int usuario(String username, String rol, String hash, boolean activo) {
        return id("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,?,?,?,0,SYSUTCDATETIME())",
                username, username, hash, rol, activo);
    }
    private int cliente(String nombre, boolean activo) {
        return id("INSERT dbo.cliente(nombre,activo,version,creado_en) OUTPUT INSERTED.id VALUES(?,?,0,SYSUTCDATETIME())", nombre, activo);
    }
    private int operacion(String tipo) {
        return id("INSERT dbo.operacion(actor_id,tipo,clave_idempotencia,huella_comando,motivo,registrado_en,recibo_json) OUTPUT INSERTED.id VALUES(?,?,?,CONVERT(binary(32),0),'fixture',SYSUTCDATETIME(),'{}')",
                admin, tipo, UUID.randomUUID().toString());
    }
    private int venta(String numero, int cliente, int vendedor, String fecha) {
        return id("INSERT dbo.venta(numero_guia,cliente_id,vendedor_id,fecha_entrega,cantidad_docenas,origen,operacion_alta_id,version) OUTPUT INSERTED.id VALUES(?,?,?,CONVERT(date,?),1,'NUEVA',?,0)",
                numero, cliente, vendedor, fecha, operacion("REGISTRAR_GUIA"));
    }
    private int guia(String numero, int cliente, int vendedor, String fecha, String monto) {
        int g = venta(numero, cliente, vendedor, fecha); ajuste(g, cliente, "INICIAL", monto, fecha); return g;
    }
    private int ajuste(int guia, int cliente, String tipo, String monto, String fecha) {
        int op = operacion(tipo.equals("INICIAL") ? "REGISTRAR_GUIA" : "CORREGIR_IMPORTE_GUIA");
        return insertarAjuste(guia, cliente, tipo, monto, fecha, op);
    }
    private int insertarAjuste(int guia, int cliente, String tipo, String monto, String fecha, int op) {
        return id("INSERT dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) OUTPUT INSERTED.id VALUES(?,?,?,?,CONVERT(decimal(19,2),?),CONVERT(date,?),1)",
                guia, cliente, op, tipo, monto, fecha);
    }
    private void anular(int guia, int cliente, String monto, String fecha) {
        int op = operacion("ANULAR_GUIA"); insertarAjuste(guia, cliente, "ANULACION", monto, fecha, op);
        jdbc.update("UPDATE dbo.venta SET operacion_anulacion_id=? WHERE id=?", op, guia);
    }
    private HttpResponse<String> get(String ruta, String usuario) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + ruta)).GET();
        if (usuario != null) req.header("Cookie", sesiones.cookie("http://127.0.0.1:" + port, usuario, secret));
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }
    private JsonNode ok(String ruta) throws Exception {
        var r = get(ruta, "admin.f6b"); assertEquals(200, r.statusCode(), r.body()); return json.readTree(r.body());
    }
    private void monto(String esperado, JsonNode n) { assertEquals(new java.math.BigDecimal(esperado), n.decimalValue().setScale(2)); }

    @Test void entregaMovimientosCorreccionesAnulacionesYFecha() throws Exception {
        var antes = filasFinancieras();
        var r = ok(ROOT + OCT);
        monto("170.07", r.get("ventasPorEntrega").get("importeInicial"));
        monto("-10.00", r.get("ventasPorEntrega").get("correccionesNetasAcumuladas"));
        monto("80.00", r.get("ventasPorEntrega").get("anulacionesAcumuladas"));
        monto("80.07", r.get("ventasPorEntrega").get("importeVigenteActual"));
        monto("210.10", r.get("movimientosVentasPeriodo").get("iniciales"));
        assertEquals(3, r.get("guias").get("totalElementos").asInt());
        var anulada = r.get("guias").get("contenido").get(2);
        assertEquals("960001", anulada.get("numeroGuia").asText());
        assertEquals("ANULADA", anulada.get("estado").asText());
        assertEquals("2025-12-10", anulada.get("fechaAnulacion").asText());
        monto("0.00", anulada.get("importesAcumulados").get("importeVigenteActual"));
        var nov = ok(ROOT + NOV + "&perspectiva=MOVIMIENTOS");
        monto("40.03", nov.get("ventasPorEntrega").get("importeVigenteActual"));
        monto("30.05", nov.get("movimientosVentasPeriodo").get("iniciales"));
        monto("-10.00", nov.get("movimientosVentasPeriodo").get("neto"));
        assertEquals(3, nov.get("guias").get("totalElementos").asInt());
        var dic = ok(ROOT + "desde=2025-12-01&hasta=2025-12-31&perspectiva=MOVIMIENTOS");
        monto("-80.00", dic.get("movimientosVentasPeriodo").get("neto"));
        assertEquals(1, dic.get("guias").get("totalElementos").asInt());
        assertEquals(antes, filasFinancieras(), "Los GET conservan filas financieras, operaciones e historial");
    }
    private List<Map<String,Object>> filasFinancieras() {
        var filas = new ArrayList<Map<String,Object>>();
        for (String tabla : List.of("venta", "ajuste", "cobranza", "pago", "aplicacion_pago", "compensacion_aplicacion", "reversion_pago", "operacion", "historial_cambio"))
            filas.addAll(jdbc.queryForList("SELECT * FROM dbo." + tabla + " ORDER BY id"));
        filas.forEach(f -> f.replaceAll((columna, valor) -> valor instanceof byte[] bytes
                ? Base64.getEncoder().encodeToString(bytes) : valor));
        return filas;
    }
    @Test void filtrosIndividualesCombinadosYVacios() throws Exception {
        assertEquals(2, ok(ROOT + OCT + "&vendedorId=" + seller).get("guias").get("totalElementos").asInt());
        assertEquals(2, ok(ROOT + OCT + "&clienteId=" + c1).get("guias").get("totalElementos").asInt());
        assertEquals(1, ok(ROOT + OCT + "&clienteId=" + c2 + "&vendedorId=" + other).get("guias").get("totalElementos").asInt());
        for (String filtros : List.of("&clienteId=" + c1 + "&vendedorId=" + other, "&clienteId=2147483647", "&vendedorId=2147483647")) {
            var r = ok(ROOT + OCT + filtros); assertEquals(0, r.get("guias").get("totalElementos").asInt());
            monto("0.00", r.get("ventasPorEntrega").get("importeInicial"));
        }
        assertEquals(0, ok(ROOT + "desde=2099-01-01&hasta=2099-01-01").get("guias").get("totalElementos").asInt());
    }
    @Test void agrupacionesSinDuplicacionYConNetoCero() throws Exception {
        for (String tipo : List.of("VENDEDOR", "CLIENTE")) {
            var r = ok("/api/admin/reportes/ventas/agrupaciones?" + OCT + "&agruparPor=" + tipo);
            assertEquals(2, r.get("grupos").get("totalElementos").asInt());
            java.math.BigDecimal suma = java.math.BigDecimal.ZERO;
            for (var g : r.get("grupos").get("contenido")) suma = suma.add(g.get("ventasPorEntrega").get("importeVigenteActual").decimalValue());
            assertEquals(0, suma.compareTo(new java.math.BigDecimal("80.07")));
        }
        var nov = ok("/api/admin/reportes/ventas/agrupaciones?" + NOV + "&agruparPor=VENDEDOR");
        assertEquals(2, nov.get("grupos").get("totalElementos").asInt());
        var cero = nov.get("grupos").get("contenido").get(0);
        assertEquals(admin, cero.get("id").asInt()); monto("0.00", cero.get("movimientosVentasPeriodo").get("neto"));
        assertEquals(1, cero.get("movimientosVentasPeriodo").get("cantidadGuiasConMovimientos").asInt());
    }
    @Test void paginasEstablesEmpatesYTotales() throws Exception {
        var ids = new ArrayList<Integer>();
        for (int p = 0; p < 3; p++) {
            var r = ok(ROOT + OCT + "&size=1&page=" + p);
            monto("80.07", r.get("ventasPorEntrega").get("importeVigenteActual"));
            assertEquals(3, r.get("guias").get("totalPaginas").asInt());
            assertEquals(p < 2, r.get("guias").get("hasNext").asBoolean());
            ids.add(r.get("guias").get("contenido").get(0).get("id").asInt());
        }
        assertEquals(List.of(d, b, a), ids);
        assertEquals(0, ok(ROOT + OCT + "&page=100").get("guias").get("contenido").size());
        var m = ok(ROOT + OCT + "&perspectiva=MOVIMIENTOS&size=2");
        assertEquals(d, m.get("guias").get("contenido").get(0).get("id").asInt());
        assertEquals(c, m.get("guias").get("contenido").get(1).get("id").asInt());
        var g = ok("/api/admin/reportes/ventas/agrupaciones?" + OCT + "&agruparPor=CLIENTE&size=1&page=1");
        assertEquals(c2, g.get("grupos").get("contenido").get(0).get("id").asInt());
        monto("80.07", g.get("ventasPorEntrega").get("importeVigenteActual"));
    }
    @Test void contratoYSeguridadHttpYServicio() throws Exception {
        for (String ruta : List.of(ROOT + OCT, "/api/admin/reportes/ventas/agrupaciones?" + OCT + "&agruparPor=CLIENTE")) {
            assertEquals(200, get(ruta, "admin.f6b").statusCode());
            assertEquals(403, get(ruta, "seller.f6b").statusCode());
            assertEquals(401, get(ruta, null).statusCode());
            assertEquals(401, get(ruta, "inactive.f6b").statusCode());
        }
        for (String params : List.of("desde=x&hasta=2025-10-31", "desde=2025-10-01", OCT + "&clienteId=0", OCT + "&vendedorId=-1",
                OCT + "&perspectiva=X", OCT + "&page=-1", OCT + "&size=101", "desde=2025-11-01&hasta=2025-10-01"))
            assertEquals(400, get(ROOT + params, "admin.f6b").statusCode());
        assertEquals(400, get("/api/admin/reportes/ventas/agrupaciones?" + OCT, "admin.f6b").statusCode());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("seller.f6b", "",
                AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {
            var servicio = context.getBean(ReporteVentasService.class);
            assertThrows(org.springframework.security.access.AccessDeniedException.class,
                    () -> servicio.obtener(LocalDate.of(2025,10,1), LocalDate.of(2025,10,31), null, null, Perspectiva.ENTREGA, 0, 20));
            assertThrows(org.springframework.security.access.AccessDeniedException.class,
                    () -> servicio.agrupar(LocalDate.of(2025,10,1), LocalDate.of(2025,10,31), null, null, Agrupacion.CLIENTE, 0, 20));
        } finally { SecurityContextHolder.clearContext(); }
    }
    @Test void integridadParticipanteFueraDePaginaYFueraDelPeriodo() throws Exception {
        try {
            jdbc.update("UPDATE dbo.venta SET fecha_entrega='2025-10-01' WHERE id=?", fuera);
            assertEquals(500, get(ROOT + OCT + "&size=1", "admin.f6b").statusCode());
            assertEquals(500, get("/api/admin/reportes/ventas/agrupaciones?" + OCT + "&agruparPor=CLIENTE", "admin.f6b").statusCode());
            assertEquals(200, get(ROOT + OCT + "&clienteId=" + c2, "admin.f6b").statusCode());
        } finally { jdbc.update("UPDATE dbo.venta SET fecha_entrega='2025-01-01' WHERE id=?", fuera); }
        try {
            jdbc.update("UPDATE dbo.ajuste SET cliente_id=? WHERE id=?", c2, cargo);
            assertEquals(500, get(ROOT + NOV + "&perspectiva=ENTREGA", "admin.f6b").statusCode());
        } finally { jdbc.update("UPDATE dbo.ajuste SET cliente_id=? WHERE id=?", c1, cargo); }
    }
    @Test void snapshotMantieneTotalesYDetalleTrasCommitIntermedio() throws Exception {
        DataSource ds = context.getBean(DataSource.class);
        var repo = new ReporteVentasRepository(ds) {
            @Override public long contarGuias(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente, Perspectiva perspectiva) {
                // Otra sesión confirma el cambio después de la primera lectura SNAPSHOT.
                try (var cn = conexion(); var st = cn.prepareStatement("UPDATE dbo.ajuste SET monto=15.01 WHERE id=?")) {
                    st.setInt(1, cargo); assertEquals(1, st.executeUpdate());
                } catch (SQLException e) { throw new IllegalStateException(e); }
                return super.contarGuias(desde, hasta, vendedor, cliente, perspectiva);
            }
        };
        var servicio = new ReporteVentasServiceImpl(repo, context.getBean(PlatformTransactionManager.class), Clock.systemUTC());
        try {
            var r = servicio.obtener(LocalDate.of(2025,10,1), LocalDate.of(2025,10,31), null, null, Perspectiva.ENTREGA, 0, 20);
            assertEquals(new java.math.BigDecimal("80.07"), r.ventasPorEntrega().importeVigenteActual());
            assertEquals(new java.math.BigDecimal("60.03"), r.guias().contenido().stream().filter(g -> g.id().equals(b)).findFirst().orElseThrow()
                    .importesAcumulados().importeVigenteActual());
            monto("85.07", ok(ROOT + OCT).get("ventasPorEntrega").get("importeVigenteActual"));
        } finally { jdbc.update("UPDATE dbo.ajuste SET monto=10.01 WHERE id=?", cargo); }
        try (var cn = ds.getConnection()) { assertEquals(Connection.TRANSACTION_READ_COMMITTED, cn.getTransactionIsolation()); }
    }
}
