package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.testsupport.ContainerOnlyDriver;
import com.lionsun.testsupport.IsolatedSqlServer;
import com.lionsun.testsupport.SesionesPrueba;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@Isolated("SQL efimero propio para apertura y restauracion")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AperturaHistoricaIT {
    private static final String RUTA = "/api/admin/guias/apertura-historica";
    private static final String CORTE = "2026-11-01";
    private static final String HOY = "2026-11-30";
    private static final String PERIODO = "?desde=" + CORTE + "&hasta=" + HOY;
    private static final String ADMIN = "admin.apertura", VENDEDOR = "vendedor.apertura", LECTOR = "lector.apertura";
    private static final String[] DOCUMENTOS = {"20000000101", "20000000102", "20000000103", "20000000104"};
    private final String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String clave = "Ls!" + UUID.randomUUID() + "x9";
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newHttpClient();
    private final int[] empresas = new int[4];
    private SesionesPrueba sesiones;
    private MSSQLServerContainer sql;
    private String capacidad;
    private String restaurada;
    private ConfigurableApplicationContext contexto;
    private JdbcTemplate jdbc;
    private String origen;
    private int vieja, segunda, corregible, anulable, reversible, credito, destinoCredito, distribuciones;
    private Map<String,Object> solicitudOriginal;
    private String reciboOriginal;
    @TempDir Path copia;

    @BeforeAll void iniciar() throws Exception {
        sql = IsolatedSqlServer.newContainer();
        sql.start();
        ejecutarSql("CREATE DATABASE [" + database + "]");
        ejecutarSql("ALTER DATABASE [" + database + "] SET ALLOW_SNAPSHOT_ISOLATION ON");
        capacidad = ContainerOnlyDriver.authorize(sql, database);
        var previo = new SimpleDriverDataSource(new ContainerOnlyDriver(), capacidad, sql.getUsername(), sql.getPassword());
        Flyway.configure().dataSource(previo).target("11").load().migrate();
        var hash = new BCryptPasswordEncoder(12).encode(clave);
        try (var conexion = previo.getConnection()) {
            jdbc = new JdbcTemplate(new SingleConnectionDataSource(conexion, true));
            usuario(ADMIN, "ADMINISTRADOR", hash);
            usuario(VENDEDOR, "VENDEDOR", hash);
            usuario(LECTOR, "LECTOR", hash);
            for (int i = 0; i < empresas.length; i++) empresas[i] = cliente("FICTICIA " + i, DOCUMENTOS[i], i != 1);
            corregible = cliente("FICTICIO correccion", null, true);
            anulable = cliente("FICTICIO anulacion", null, true);
            reversible = cliente("FICTICIO reversion", null, true);
            credito = cliente("FICTICIO credito", null, true);
            distribuciones = cliente("FICTICIO prioridad y manual", null, true);
        }
        abrir(capacidad, true);
        assertEquals("12", jdbc.queryForObject("SELECT TOP 1 version FROM dbo.flyway_schema_history ORDER BY installed_rank DESC", String.class));
        jdbc.update("INSERT dbo.lote_apertura_historica VALUES (1,?,'Fuente ficticia','EN_CARGA')", CORTE);
    }

    private void abrir(String destino, boolean migrar) {
        sesiones = new SesionesPrueba();
        String miembros = java.util.stream.IntStream.range(0,4)
            .mapToObj(i -> empresas[i] + ":" + DOCUMENTOS[i]).collect(java.util.stream.Collectors.joining(","));
        contexto = new SpringApplicationBuilder(LionsunSystemV1Application.class).initializers(app -> {
            var generic = (GenericApplicationContext) app;
            generic.registerBean("relojApertura", BeanPostProcessor.class, () -> new BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean, String nombre) {
                    return nombre.equals("applicationClock")
                        ? Clock.fixed(Instant.parse("2026-11-30T15:00:00Z"), ZoneOffset.UTC) : bean;
                }
            });
            generic.registerBean("dataSource", HikariDataSource.class, () -> {
                var ds = new HikariDataSource();
                ds.setDriverClassName(ContainerOnlyDriver.class.getName());
                ds.setJdbcUrl(destino);
                ds.setUsername(sql.getUsername());
                ds.setPassword(sql.getPassword());
                ds.setMaximumPoolSize(3);
                return ds;
            }, bd -> bd.setDestroyMethodName("close"));
            var props = new HashMap<String,Object>();
            for (String prefijo : List.of("spring.datasource", "spring.flyway")) {
                props.put(prefijo + ".url", destino);
                props.put(prefijo + ".driver-class-name", ContainerOnlyDriver.class.getName());
                props.put(prefijo + (prefijo.endsWith("flyway") ? ".user" : ".username"), sql.getUsername());
                props.put(prefijo + ".password", sql.getPassword());
            }
            props.put("spring.flyway.enabled", migrar);
            props.put("spring.flyway.clean-disabled", true);
            props.put("spring.jpa.hibernate.ddl-auto", "validate");
            props.put("spring.sql.init.mode", "never");
            props.put("server.port", 0);
            props.put("server.address", "127.0.0.1");
            props.put("server.servlet.session.cookie.secure", false);
            props.put("lionsun.body-secret.habilitado", "true");
            props.put("lionsun.body-secret.miembros", miembros);
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("sql-apertura-propio", props));
        }).run();
        origen = "http://127.0.0.1:" + contexto.getEnvironment().getProperty("local.server.port");
        jdbc = new JdbcTemplate(contexto.getBean(javax.sql.DataSource.class));
    }

    @AfterAll void cerrar() {
        try { if (contexto != null) contexto.close(); }
        finally {
            if (restaurada != null) ContainerOnlyDriver.revoke(restaurada);
            if (capacidad != null) ContainerOnlyDriver.revoke(capacidad);
            if (sql != null) sql.stop();
        }
    }

    @Test @Order(1) void aperturaTotalYParcialIncluyeClienteInactivoSinIngresos() throws Exception {
        assertEquals(CORTE, get(RUTA).get("fechaCorte").asText());
        solicitudOriginal = datos(empresas[0], "000101", "2023-10-15", "1000.00", "400.00", "600.00");
        var r = enviar("POST", RUTA, ADMIN, solicitudOriginal, "apertura-original", true);
        assertEquals(201, r.statusCode(), r.body());
        reciboOriginal = r.body();
        var g = json.readTree(reciboOriginal).get("guia");
        vieja = g.get("id").asInt();
        assertEquals("HISTORICA",g.get("origen").asText());
        assertEquals("000101",g.get("numeroGuia").asText());
        assertTrue(g.get("vendedorId").isNull());
        monto("1000.00",g.get("importeInicial"));
        monto("600.00",g.get("saldoInicial"));
        monto("400.00",g.get("aperturaHistorica").get("pagoPrevioDocumentado"));
        assertEquals(CORTE,g.get("aperturaHistorica").get("fechaCorte").asText());
        segunda = apertura(empresas[0],"000102","2024-10-15","300.00",null,"300.00");
        int desconocida = apertura(empresas[1],"000103","2022-05-05",null,null,"300.00");
        assertTrue(get("/api/guias/" + desconocida).get("importeInicial").isNull());
        assertFalse(get("/api/clientes/" + empresas[1]).get("activo").asBoolean());
        apertura(empresas[3],"000104","2025-10-15","50.00",null,"50.00");
        monto("900.00",cuenta(empresas[0]).get("deudaPendienteTotal"));
        assertTrue(cuenta(empresas[0]).get("ultimoPago").isNull());
        var detalle = get("/api/admin/reportes/deudores/" + empresas[0] + "/guias");
        assertEquals("MAS_90",detalle.get("guias").get("contenido").get(0).get("tramo").asText());
        assertEquals(0, contar("pago")); assertEquals(0, contar("aplicacion_pago"));
        var cobros = get("/api/admin/reportes/cobranzas" + PERIODO);
        monto("0.00",cobros.get("totales").get("neto"));
        assertEquals("0",enviar("GET","/api/admin/reportes/cobranzas/exportacion"+PERIODO,ADMIN,null,null,false)
            .headers().firstValue("X-Export-Rows").orElseThrow());
        assertEquals(CORTE,jdbc.queryForObject("SELECT CONVERT(varchar(10),fecha_efectiva,23) FROM dbo.ajuste WHERE venta_id=?",String.class,vieja));
        var mov = get("/api/admin/clientes/"+empresas[0]+"/movimientos-guias?guiaId="+vieja);
        assertEquals("APERTURA_HISTORICA",mov.get("movimientos").get("contenido").get(0).get("tipo").asText());
    }

    @Test @Order(2) void permisosConflictosCargaYRollback() throws Exception {
        var filas=contar("venta");
        assertEquals(403,enviar("POST",RUTA,VENDEDOR,solicitudOriginal,"denegado-v",true).statusCode());
        assertEquals(403,enviar("POST",RUTA,LECTOR,solicitudOriginal,"denegado-l",true).statusCode());
        assertEquals(403,enviar("POST",RUTA,ADMIN,solicitudOriginal,"sin-csrf",false).statusCode());
        assertEquals(401,enviar("POST",RUTA,null,solicitudOriginal,"sin-sesion",true).statusCode());
        assertEquals(reciboOriginal,enviar("POST",RUTA,ADMIN,solicitudOriginal,"apertura-original",true).body());
        assertEquals(409,enviar("POST",RUTA,ADMIN,solicitudOriginal,"otra-clave",true).statusCode());
        var mismaFila=new HashMap<>(solicitudOriginal);
        mismaFila.put("numeroGuia","000199");
        assertEquals(409,enviar("POST",RUTA,ADMIN,mismaFila,"misma-fila-otro-numero",true).statusCode());
        var cambio=new HashMap<>(solicitudOriginal);
        cambio.put("saldoApertura",new BigDecimal("599.00"));
        cambio.put("referenciaConciliacion","soporte de ensayo");
        assertEquals(409,enviar("POST",RUTA,ADMIN,cambio,"apertura-original",true).statusCode());
        assertEquals(400,enviar("POST",RUTA,ADMIN,datos(empresas[0],"000105","2024-01-01","90",null,"100"),"exceso",true).statusCode());
        assertEquals(400,enviar("POST",RUTA,ADMIN,datos(empresas[0],"000105","2024-01-01","100","30","65"),"discordante",true).statusCode());
        assertEquals(400,enviar("POST",RUTA,ADMIN,datos(empresas[0],"000105",CORTE,null,null,"100"),"entrega-corte",true).statusCode());
        assertEquals(400,enviar("POST",RUTA,ADMIN,datos(empresas[0],"000105","2024-01-01",null,null,"0"),"cero",true).statusCode());
        assertEquals(409,enviar("POST","/api/cobranzas",ADMIN,datosPago(empresas[0],HOY,"15"),"lote-abierto",true).statusCode());
        assertEquals(filas,contar("venta")); assertEquals(0,contar("pago"));
        jdbc.execute("ALTER TABLE dbo.historial_cambio ADD CONSTRAINT ck_apertura_rollback CHECK (venta_id IS NULL OR despues_json NOT LIKE '%000107%')");
        try {
            var fallida=enviar("POST",RUTA,ADMIN,datos(empresas[0],"000107","2024-01-01",null,null,"10"),"rollback",true);
            assertEquals(500,fallida.statusCode());
            assertEquals(filas,contar("venta")); assertEquals(filas,contar("ajuste"));
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='rollback'",Integer.class));
        } finally { jdbc.execute("ALTER TABLE dbo.historial_cambio DROP CONSTRAINT ck_apertura_rollback"); }
        var alta=datos(empresas[3],"000108","2024-01-01",null,null,"1");
        var a=CompletableFuture.supplyAsync(()->enviarConcurrente(alta));
        var b=CompletableFuture.supplyAsync(()->enviarConcurrente(alta));
        assertEquals(a.get(),b.get());
        assertEquals(filas+1,contar("venta"));
        apertura(corregible,"000110","2023-10-15",null,null,"600");
        apertura(anulable,"000111","2023-10-15",null,null,"600");
        apertura(reversible,"000112","2023-10-15",null,null,"600");
        apertura(credito,"000113","2023-10-15",null,null,"100");
        apertura(distribuciones,"000115","2023-10-15",null,null,"100");
        apertura(distribuciones,"000116","2024-10-15",null,null,"80");
        int clienteChrome=cliente("FICTICIO Chrome apertura",null,true);
        probarChrome();
        monto("600.01",cuenta(clienteChrome).get("deudaPendienteTotal"));
        assertEquals(0,contar("pago"));
        assertEquals(1,jdbc.update("UPDATE dbo.lote_apertura_historica SET estado='CONCILIADO' WHERE id=1 AND estado='EN_CARGA'"));
        assertEquals(409,enviar("POST",RUTA,ADMIN,datos(empresas[0],"000109","2024-01-01",null,null,"100"),"cerrado",true).statusCode());
        assertEquals(reciboOriginal,enviar("POST",RUTA,ADMIN,solicitudOriginal,"apertura-original",true).body());
    }

    @Test @Order(3) void fifoCorteVentasDeudoresInicioCsvYBodySecret() throws Exception {
        post("/api/guias",Map.of("clienteId",empresas[0],"numeroGuia","000120","fechaEntrega",HOY,"cantidadDocenas",1,"importeTotal",200));
        assertEquals(409,enviar("POST","/api/cobranzas",ADMIN,datosPago(empresas[0],"2026-10-31","700"),"anterior-corte",true).statusCode());
        assertEquals(0,contar("pago"));
        var cobro=post("/api/cobranzas",datosPago(empresas[0],CORTE,"700"));
        var aplicaciones=cobro.get("aplicaciones");
        assertEquals(vieja,aplicaciones.get(0).get("guiaId").asInt());
        assertEquals(segunda,aplicaciones.get(1).get("guiaId").asInt());
        monto("600.00",aplicaciones.get(0).get("importeAplicado"));
        monto("100.00",aplicaciones.get(1).get("importeAplicado"));
        monto("400.00",cuenta(empresas[0]).get("deudaPendienteTotal"));
        var ventas=get("/api/admin/reportes/ventas"+PERIODO);
        monto("200.00",ventas.get("ventasPorEntrega").get("importeInicial"));
        var resumen=get("/api/admin/reportes/resumen"+PERIODO);
        monto("200.00",resumen.get("ventasPorEntrega").get("importeVigenteActual"));
        monto("700.00",resumen.get("cobranzasPeriodo").get("neto"));
        monto("400.00",get("/api/admin/reportes/deudores?clienteId="+empresas[0]).get("totales").get("deudaPendienteTotal"));
        var csv=enviar("GET","/api/admin/reportes/cobranzas/exportacion"+PERIODO,ADMIN,null,null,false);
        assertEquals(200,csv.statusCode());
        assertEquals("1",csv.headers().firstValue("X-Export-Rows").orElseThrow());
        var linea=csv.body().lines().skip(1).findFirst().orElseThrow();
        assertEquals("700.00",linea.split(";",-1)[11]);
        var body=enviar("GET","/api/admin/reportes/body-secret",LECTOR,null,null,false);
        assertEquals(200,body.statusCode(),body.body());
        var grupo=json.readTree(body.body());
        assertEquals(4,grupo.get("empresas").size());
        monto("751.00",grupo.get("deudaTotal"));
        monto("400.00",grupo.get("empresas").get(0).get("deudaPendiente"));
        monto("300.00",grupo.get("empresas").get(1).get("deudaPendiente"));
        monto("0.00",grupo.get("empresas").get(2).get("deudaPendiente"));
        monto("51.00",grupo.get("empresas").get(3).get("deudaPendiente"));
        assertEquals(403,enviar("GET","/api/admin/reportes/body-secret",VENDEDOR,null,null,false).statusCode());
        post("/api/cobranzas",datosPago(empresas[0],HOY,"200"));
        post("/api/cobranzas",datosPago(empresas[2],HOY,"20"));
        post("/api/cobranzas",datosPago(empresas[3],HOY,"1"));
        grupo=get("/api/admin/reportes/body-secret");
        monto("550.00",grupo.get("deudaTotal"));
        monto("20.00",grupo.get("empresas").get(2).get("creditoDisponible"));
        for (var empresa : grupo.get("empresas")) {
            var ficha=cuenta(empresa.get("clienteId").asInt());
            monto(empresa.get("deudaPendiente").decimalValue().toPlainString(),ficha.get("deudaPendienteTotal"));
            monto(empresa.get("creditoDisponible").decimalValue().toPlainString(),ficha.get("creditoDisponible"));
        }
        jdbc.update("UPDATE dbo.cliente SET documento='20000000999' WHERE id=?",empresas[3]);
        try {
            var discordante=enviar("GET","/api/admin/reportes/body-secret",ADMIN,null,null,false);
            assertEquals(503,discordante.statusCode()); assertFalse(json.readTree(discordante.body()).has("deudaTotal"));
        } finally { jdbc.update("UPDATE dbo.cliente SET documento=? WHERE id=?",DOCUMENTOS[3],empresas[3]); }
    }

    @Test @Order(4) void creditoCorreccionesAnulacionYReversion() throws Exception {
        var nuevo=datosPago(credito,HOY,"140");
        nuevo.put("modoDistribucion","GUIA");
        nuevo.put("guiaId",idGuia("000113"));
        var pago=post("/api/cobranzas",nuevo);
        destinoCredito=post("/api/guias",Map.of("clienteId",credito,"numeroGuia","000114","fechaEntrega",HOY,
            "cantidadDocenas",1,"importeTotal",60)).get("guia").get("id").asInt();
        var antes=cuenta(credito);
        monto("40",antes.get("creditoDisponible"));
        post("/api/clientes/"+credito+"/credito/aplicaciones",Map.of("guiaId",destinoCredito,"monto",25,"motivo","Aplicacion explicita"));
        monto("15",cuenta(credito).get("creditoDisponible"));
        monto("35",cuenta(credito).get("deudaPendienteTotal"));
        monto("140",get("/api/admin/reportes/cobranzas"+PERIODO+"&clienteId="+credito).get("totales").get("neto"));
        assertTrue(pago.get("pagoId").asInt()>0);

        for (int cliente : new int[]{corregible,anulable,reversible}) post("/api/cobranzas",datosPago(cliente,HOY,"250"));
        cambiarImporte(idGuia("000110"),"200");
        monto("50",cuenta(corregible).get("creditoDisponible")); monto("0",cuenta(corregible).get("deudaPendienteTotal"));
        int guia=idGuia("000111");
        post("/api/admin/guias/"+guia+"/anulacion",Map.of("version",version(guia),"motivo","Anulacion ficticia"));
        monto("250",cuenta(anulable).get("creditoDisponible")); monto("0",cuenta(anulable).get("deudaPendienteTotal"));
        int pagoReversible=jdbc.queryForObject("SELECT p.id FROM dbo.pago p JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id=?",Integer.class,reversible);
        post("/api/admin/pagos/"+pagoReversible+"/reversion",Map.of("motivo","Reversion ficticia"));
        monto("600",cuenta(reversible).get("deudaPendienteTotal"));
        monto("0",cuenta(reversible).get("creditoDisponible"));
        monto("260",get("/api/admin/reportes/ventas"+PERIODO).get("ventasPorEntrega").get("importeInicial"));
    }

    @Test @Order(5) void restauraCopiaEfimeraYMantieneReciboAuditoriaYSaldos() throws Exception {
        String destino = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
        String backup = "/var/opt/mssql/data/" + database + ".bak";
        int operaciones=contar("operacion");
        var cuentaAntes=cuenta(empresas[0]);
        contexto.close(); contexto=null;
        ejecutarSql("BACKUP DATABASE ["+database+"] TO DISK='"+backup+"' WITH COPY_ONLY,CHECKSUM");
        Path archivo = copia.resolve("apertura-ficticia.bak");
        sql.copyFileFromContainer(backup, archivo.toString());
        ContainerOnlyDriver.revoke(capacidad); capacidad=null;
        sql.stop();
        sql=IsolatedSqlServer.newContainer();
        sql.start();
        sql.copyFileToContainer(MountableFile.forHostPath(archivo,0644),backup);
        ejecutarSql("RESTORE VERIFYONLY FROM DISK='"+backup+"' WITH CHECKSUM");
        var archivos=archivosRespaldo(backup);
        ejecutarSql("RESTORE DATABASE ["+destino+"] FROM DISK='"+backup+"' WITH CHECKSUM, MOVE '"
            + archivos.get("D") + "' TO '/var/opt/mssql/data/"+destino+".mdf', MOVE '"
            + archivos.get("L") + "' TO '/var/opt/mssql/data/"+destino+".ldf'");
        restaurada=ContainerOnlyDriver.authorize(sql,destino);
        abrir(restaurada,false);
        assertEquals(cuentaAntes,cuenta(empresas[0]));
        assertEquals(reciboOriginal,enviar("POST",RUTA,ADMIN,solicitudOriginal,"apertura-original",true).body());
        assertEquals(operaciones,contar("operacion"));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id WHERE o.clave_idempotencia='apertura-original' AND JSON_VALUE(h.despues_json,'$.referencia')='fila-000101'",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id=? AND tipo='APERTURA_HISTORICA'",Integer.class,vieja));
    }

    @Test @Order(6) void aplicaPrioridadYManualSobreLaBaseRestaurada() throws Exception {
        int anterior=idGuia("000115"), preferida=idGuia("000116");
        var actualizada=enviar("PATCH","/api/guias/"+anterior,ADMIN,
            Map.of("version",version(anterior),"cantidadDocenas",3,"motivo","Documento historico cotejado"),"docenas",true);
        assertEquals(200,actualizada.statusCode(),actualizada.body());
        var ficha=json.readTree(actualizada.body()).get("guia");
        assertEquals(3,ficha.get("cantidadDocenas").asInt()); monto("100",ficha.get("saldoInicial"));
        var prioridad=datosPago(distribuciones,HOY,"95");
        prioridad.put("modoDistribucion","GUIA");
        prioridad.put("guiaId",preferida);
        var recibo=post("/api/cobranzas",prioridad).get("aplicaciones");
        assertEquals(preferida,recibo.get(0).get("guiaId").asInt());
        monto("80",recibo.get(0).get("importeAplicado"));
        assertEquals(anterior,recibo.get(1).get("guiaId").asInt());
        monto("15",recibo.get(1).get("importeAplicado"));
        var manual=datosPago(distribuciones,HOY,"20");
        manual.put("modoDistribucion","MANUAL");
        manual.put("aplicaciones",List.of(Map.of("guiaId",anterior,"monto",20)));
        post("/api/cobranzas",manual);
        monto("65",cuenta(distribuciones).get("deudaPendienteTotal"));
        assertEquals(409,enviar("PATCH","/api/guias/"+anterior,ADMIN,
            Map.of("version",version(anterior),"cantidadDocenas",4,"motivo","Con antecedentes"),"docenas-con-pago",true).statusCode());
        var total=contar("pago");
        manual.put("aplicaciones",List.of(Map.of("guiaId",vieja,"monto",20)));
        assertEquals(409,enviar("POST","/api/cobranzas",ADMIN,manual,"manual-otro-cliente",true).statusCode());
        assertEquals(total,contar("pago"));
    }

    private String enviarConcurrente(Map<String,Object> alta) {
        try {
            var r=enviar("POST",RUTA,ADMIN,alta,"concurrente",true);
            assertEquals(201,r.statusCode(),r.body()); return r.body();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private void probarChrome() throws Exception {
        assertTrue(java.nio.file.Files.exists(Path.of("frontend/dist/frontend/browser/index.html")),
            "Compilar Angular antes de probar apertura en Chrome");
        var comando=new ProcessBuilder("node.exe","dev/sesion-chrome.tests.mjs").redirectErrorStream(true);
        comando.environment().put("LIONSUN_TEST_ORIGIN",origen);
        comando.environment().put("LIONSUN_TEST_PASSWORD",clave);
        comando.environment().put("LIONSUN_TEST_APERTURA","true");
        var proceso=comando.start();
        try {
            assertTrue(proceso.waitFor(60,java.util.concurrent.TimeUnit.SECONDS),"Chrome no terminó la comprobación de apertura");
            String salida=new String(proceso.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            assertFalse(salida.contains(clave),"La salida contiene una credencial efímera");
            assertEquals(0,proceso.exitValue(),salida);
            assertTrue(salida.contains("CHROME_APERTURA_OK"),salida);
            System.out.println("CHROME_APERTURA_OK");
        } finally { if(proceso.isAlive()) proceso.destroyForcibly(); }
    }
    private void ejecutarSql(String comando) throws Exception {
        try(var c=DriverManager.getConnection(sql.getJdbcUrl(),sql.getUsername(),sql.getPassword());var s=c.createStatement()) { s.execute(comando); }
    }
    private Map<String,String> archivosRespaldo(String backup) throws Exception {
        var nombres = new HashMap<String,String>();
        try (var c=DriverManager.getConnection(sql.getJdbcUrl(),sql.getUsername(),sql.getPassword());
             var s=c.createStatement(); var archivos=s.executeQuery("RESTORE FILELISTONLY FROM DISK='"+backup+"'")) {
            while (archivos.next()) {
                var nombre=archivos.getString("LogicalName");
                assertTrue(nombre.matches("[a-zA-Z0-9_]+"));
                assertNull(nombres.put(archivos.getString("Type"),nombre));
            }
        }
        assertEquals(Set.of("D","L"),nombres.keySet());
        return nombres;
    }
    private void usuario(String nombre,String rol,String hash) {
        jdbc.update("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) VALUES (?,?,?,?,1,0,SYSUTCDATETIME())",nombre,nombre,hash,rol);
    }
    private int cliente(String nombre,String doc,boolean activo) {
        return jdbc.queryForObject("INSERT dbo.cliente(nombre,documento,activo,version,creado_en) OUTPUT inserted.id VALUES (?,?,?,0,SYSUTCDATETIME())",Integer.class,nombre,doc,activo);
    }
    private int contar(String tabla) { return jdbc.queryForObject("SELECT COUNT(*) FROM dbo."+tabla,Integer.class); }
    private int idGuia(String numero) { return jdbc.queryForObject("SELECT id FROM dbo.venta WHERE numero_guia=?",Integer.class,numero); }
    private long version(int guia) throws Exception { return get("/api/guias/"+guia).get("version").asLong(); }
    private void cambiarImporte(int guia,String importe) throws Exception {
        var r=enviar("PATCH","/api/guias/"+guia+"/importe",ADMIN,
            Map.of("version",version(guia),"nuevoImporte",new BigDecimal(importe),"motivo","Correccion ficticia"),UUID.randomUUID().toString(),true);
        assertEquals(200,r.statusCode(),r.body());
    }
    private JsonNode cuenta(int cliente) throws Exception { return get("/api/clientes/"+cliente+"/estado-cuenta"); }
    private int apertura(int cliente,String numero,String entrega,String original,String pago,String saldo) throws Exception {
        return post(RUTA,datos(cliente,numero,entrega,original,pago,saldo)).get("guia").get("id").asInt();
    }
    private Map<String,Object> datos(int cliente,String numero,String entrega,String original,String pago,String saldo) {
        var d=new HashMap<String,Object>(Map.of("loteId",1,"clienteId",cliente,"numeroGuia",numero,"fechaEntrega",entrega,
            "saldoApertura",new BigDecimal(saldo),"motivo","Conciliacion de ensayo","referencia","fila-"+numero));
        if (original!=null) d.put("importeOriginal",new BigDecimal(original));
        if (pago!=null) d.put("pagoPrevio",new BigDecimal(pago));
        return d;
    }
    private Map<String,Object> datosPago(int cliente,String fecha,String monto) {
        return new HashMap<>(Map.of("clienteId",cliente,"fechaPago",fecha,"metodoPago","EFECTIVO","modoDistribucion","FIFO","monto",new BigDecimal(monto)));
    }
    private JsonNode get(String ruta) throws Exception {
        var r=enviar("GET",ruta,ADMIN,null,null,false); assertEquals(200,r.statusCode(),r.body()); return json.readTree(r.body());
    }
    private JsonNode post(String ruta,Map<String,Object> cuerpo) throws Exception {
        var r=enviar("POST",ruta,ADMIN,cuerpo,UUID.randomUUID().toString(),true);
        assertEquals(201,r.statusCode(),r.body()); return json.readTree(r.body());
    }
    private HttpResponse<String> enviar(String metodo,String ruta,String usuario,Map<String,Object> cuerpo,String key,boolean csrf) throws Exception {
        var req=HttpRequest.newBuilder(URI.create(origen+ruta));
        String cookie=usuario==null?null:sesiones.cookie(origen,usuario,clave);
        if(cookie!=null) req.header("Cookie",cookie);
        if(csrf) {
            var token=HttpRequest.newBuilder(URI.create(origen+"/api/auth/csrf"));
            if(cookie!=null) token.header("Cookie",cookie);
            var respuesta=http.send(token.GET().build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,respuesta.statusCode());
            var nodo=json.readTree(respuesta.body());
            req.header(nodo.get("headerName").asText(),nodo.get("token").asText());
            if(cookie==null) respuesta.headers().firstValue("Set-Cookie").ifPresent(c->req.header("Cookie",c.split(";",2)[0]));
        }
        if(key!=null) req.header("Idempotency-Key",key);
        if(cuerpo!=null) req.header("Content-Type","application/json");
        return http.send(req.method(metodo,cuerpo==null?HttpRequest.BodyPublishers.noBody():
            HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo))).build(),HttpResponse.BodyHandlers.ofString());
    }
    private static void monto(String esperado,JsonNode real) {
        assertNotNull(real); assertEquals(0,new BigDecimal(esperado).compareTo(real.decimalValue()),real::toString);
    }
}
