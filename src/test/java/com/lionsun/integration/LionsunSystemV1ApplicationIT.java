package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.identidad.entity.Usuario;
import com.lionsun.identidad.entity.RolUsuario;
import com.lionsun.identidad.service.PrimerAdministradorService;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.testsupport.ContainerOnlyDriver;
import com.lionsun.testsupport.IsolatedSqlServer;
import com.lionsun.testsupport.CapturaLogs;
import com.lionsun.configuracion.ConfiguracionErroresValidacion;
import com.lionsun.configuracion.ResolverValidacionVendedor;
import ch.qos.logback.classic.Level;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import tools.jackson.databind.json.JsonMapper;

@Tag("integration")
@Isolated("Only one SQL Server test container may run at a time")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LionsunSystemV1ApplicationIT {
    private MSSQLServerContainer sql;
    private ConfigurableApplicationContext context;
    private String capability;
    private String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String password = "Ls!" + UUID.randomUUID() + "x9";
    private int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private com.lionsun.testsupport.SesionesPrueba sesiones = new com.lionsun.testsupport.SesionesPrueba();
    private final JsonMapper json = JsonMapper.builder().build();
    private final boolean diagnosticoGetF6 = Boolean.getBoolean("lionsun.f6.get.diagnostico");
    private boolean cierreFuncionalF6 = Boolean.getBoolean("lionsun.f6.cierre.funcional");
    private final MedicionGetF6 medicionGetF6 = new MedicionGetF6(cierreFuncionalF6);
    // Guarda permanente de validez, independiente de SQL y observabilidad.
    private final com.lionsun.testsupport.GuardaEsperas guardaEsperas = new com.lionsun.testsupport.GuardaEsperas();
    private com.lionsun.testsupport.GuardaEsperas.Etapa etapaPrueba(String nombre) {
        return guardaEsperas.etapa(nombre);
    }
    private UsuarioRepository users() { return context.getBean(UsuarioRepository.class); }

    @BeforeAll void start() throws Exception {
        if (diagnosticoGetF6 || cierreFuncionalF6) {
            medicionGetF6.arranqueInicio=System.nanoTime();
            getF6Evento("ARRANQUE_INICIO");
        } else Files.writeString(Path.of("target/f2-concurrency-report.txt"),"");
        sql = IsolatedSqlServer.newContainer();
        sql.start();
        try (var connection = DriverManager.getConnection(sql.getJdbcUrl(), sql.getUsername(), sql.getPassword());
                var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE [" + database + "]");
        }
        capability = ContainerOnlyDriver.authorize(sql, database);
        if(cierreFuncionalF6) getF6Evento("AISLAMIENTO base="+database+" contenedor="+sql.getContainerId()
                +" guarda="+System.identityHashCode(guardaEsperas)+" fixture="+System.identityHashCode(this));
        try (var connection = connection(); var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT COUNT(*) FROM sys.tables")) {
            assertTrue(result.next()); assertEquals(0, result.getInt(1), "Database must start empty");
        }
        long inicioSpring=System.nanoTime();
        boot();
        if (diagnosticoGetF6 || cierreFuncionalF6) getF6Evento("SPRING_FIN duracionNs="+(System.nanoTime()-inicioSpring));
        if (diagnosticoGetF6 || cierreFuncionalF6) getF6Evento("ARRANQUE_FIN duracionNs="+(System.nanoTime()-medicionGetF6.arranqueInicio));
    }
    private void boot() {
        context = new SpringApplicationBuilder(LionsunSystemV1Application.class)
                .initializers(application -> {
                    if (!sql.isRunning()) throw new IllegalStateException("Test container is not running");
                    if (!(application instanceof GenericApplicationContext generic))
                        throw new IllegalStateException("Cannot install the isolated test datasource");
                    if (diagnosticoGetF6) generic.registerBean("relojDiagnosticoGetF6",
                            org.springframework.beans.factory.config.BeanPostProcessor.class,
                            () -> new org.springframework.beans.factory.config.BeanPostProcessor() {
                                @Override public Object postProcessAfterInitialization(Object bean,String nombre) {
                                    return nombre.equals("applicationClock") && bean instanceof java.time.Clock reloj
                                            ? new RelojGetF6(reloj,medicionGetF6) : bean;
                                }
                            });
                    // No binding of external Hikari/JNDI settings can select another destination.
                    generic.registerBean("dataSource", HikariDataSource.class, () -> {
                        HikariDataSource dataSource = new HikariDataSource();
                        dataSource.setDriverClassName(ContainerOnlyDriver.class.getName());
                        dataSource.setJdbcUrl(capability);
                        dataSource.setUsername(sql.getUsername()); dataSource.setPassword(sql.getPassword());
                        dataSource.setMaximumPoolSize(3);
                        return dataSource;
                    }, definition -> definition.setDestroyMethodName("close"));
                    Map<String, Object> properties = new HashMap<>();
                    properties.put("spring.datasource.url", capability);
                    properties.put("spring.datasource.driver-class-name", ContainerOnlyDriver.class.getName());
                    properties.put("spring.datasource.username", sql.getUsername());
                    properties.put("spring.datasource.password", sql.getPassword());
                    properties.put("spring.flyway.url", capability);
                    properties.put("spring.flyway.driver-class-name", ContainerOnlyDriver.class.getName());
                    properties.put("spring.flyway.user", sql.getUsername());
                    properties.put("spring.flyway.password", sql.getPassword());
                    properties.put("spring.flyway.enabled", "true");
                    properties.put("spring.flyway.clean-disabled", "true");
                    properties.put("spring.jpa.hibernate.ddl-auto", "validate");
                    properties.put("spring.sql.init.mode", "never");
                    properties.put("LIONSUN_BOOTSTRAP_ADMIN", "false");
                    properties.put("server.servlet.session.cookie.secure", "false");
                    properties.put("server.port", "0");
                    properties.put("server.address", "127.0.0.1");
                    properties.put("spring.main.banner-mode", "off");
                    application.getEnvironment().getPropertySources().addFirst(
                            new MapPropertySource("owned-container-only", properties));
                }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
    }
    /** Los escenarios de vacío y totales absolutos necesitan datos y sesiones propios.
     * Se conserva un solo contenedor; las bases anteriores desaparecen con él. */
    private void prepararBaseVacia() throws Exception {
        guardaEsperas.exigirSinEsperas();
        assertTrue(sql.isRunning());
        if (users().count() > 0) {
            context.close();
            ContainerOnlyDriver.revoke(capability);
            database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
            sesiones = new com.lionsun.testsupport.SesionesPrueba();
            try (var cn=DriverManager.getConnection(sql.getJdbcUrl(),sql.getUsername(),sql.getPassword());
                    var st=cn.createStatement()) {
                st.execute("CREATE DATABASE ["+database+"]");
            }
            capability=ContainerOnlyDriver.authorize(sql,database);
            boot();
        }
        bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
        assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.venta"));
        assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.pago"));
    }
    private Connection connection() throws SQLException {
        try(var etapa=etapaPrueba("JDBC:abrir-fixture")) {
            var properties = new Properties();
            properties.setProperty("user", sql.getUsername()); properties.setProperty("password", sql.getPassword());
            return new ContainerOnlyDriver().connect(capability, properties);
        }
    }
    private HttpResponse<String> get(String path, String username, String secret) throws Exception {
        if(cierreF6Activo)guardaEsperas.exigirSinEsperas();
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET();
        if (username != null) builder.header("Cookie", cookieSesion(username, secret));
        HttpResponse<String> respuesta=null;
        long inicioHttp=System.nanoTime();
        try(var etapa=etapaPrueba("HTTP:GET:"+path)) {
            respuesta=client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } finally { if(cierreFuncionalF6 && cierreF6Activo) cierreF6RegistrarHttp("GET",path,respuesta,inicioHttp); }
        if(cierreF6Activo)guardaEsperas.exigirSinEsperas();
        return respuesta;
    }
    private String cookieSesion(String username, String secret) throws Exception {
        return sesiones.cookie("http://127.0.0.1:" + port, username, secret);
    }
    private HttpResponse<String> post(String body, String username, boolean csrf) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/admin/usuarios"))
                .header("Cookie", cookieSesion(username, password)).header("Content-Type", "application/json");
        if (csrf) {
            var token = json.readTree(get("/api/auth/csrf", username, password).body());
            builder.header(token.get("headerName").asText(), token.get("token").asText());
        }
        return client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    @Test @Order(1) void flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice() throws Exception {
        assertEquals(Set.of("usuarioRepository", "clienteRepository", "operacionRepository", "resumenAdministrativoRepository", "historialCambioRepository", "ventaRepository", "ajusteRepository", "cobranzaRepository", "pagoRepository", "aplicacionPagoRepository", "reversionPagoRepository", "compensacionAplicacionRepository"),
                context.getBeansOfType(org.springframework.data.repository.Repository.class).keySet());
        assertEquals(1, context.getBeansOfType(com.lionsun.clientes.service.ClienteService.class).size());
        assertEquals(1, context.getBeansOfType(com.lionsun.identidad.service.UsuarioService.class).size());
        assertEquals(1, context.getBeansOfType(PrimerAdministradorService.class).size());
        assertTrue(org.springframework.aop.support.AopUtils.isAopProxy(
                context.getBean(com.lionsun.identidad.service.UsuarioService.class)));
        assertTrue(org.springframework.aop.support.AopUtils.isAopProxy(
                context.getBean(PrimerAdministradorService.class)));
        assertTrue(org.springframework.aop.support.AopUtils.isAopProxy(
                context.getBean(com.lionsun.clientes.service.ClienteService.class)));
        assertEquals(1, context.getBeansOfType(com.lionsun.operaciones.service.EjecutorOperacion.class).size());
        assertEquals(1, context.getBeansOfType(com.lionsun.configuracion.ConfiguracionPersistencia.class).size());
        assertEquals(1, context.getBeansOfType(com.lionsun.configuracion.ConfiguracionSeguridad.class).size());
        assertEquals(1, context.getBeansOfType(com.lionsun.configuracion.ConfiguracionReloj.class).size());
        assertEquals(1, context.getBeansOfType(org.springframework.security.web.SecurityFilterChain.class).size());
        assertEquals("validate", context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals(Set.of(Usuario.class, com.lionsun.clientes.entity.Cliente.class, com.lionsun.operaciones.entity.Operacion.class, com.lionsun.auditoria.entity.HistorialCambio.class, com.lionsun.guias.entity.Venta.class, com.lionsun.guias.entity.Ajuste.class, com.lionsun.cobranzas.entity.Cobranza.class, com.lionsun.cobranzas.entity.Pago.class, com.lionsun.cobranzas.entity.AplicacionPago.class, com.lionsun.cobranzas.entity.ReversionPago.class, com.lionsun.cobranzas.entity.CompensacionAplicacion.class), context.getBean(EntityManagerFactory.class).getMetamodel()
                .getEntities().stream().map(entity -> entity.getJavaType()).collect(java.util.stream.Collectors.toSet()));
        try (var connection = connection(); var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT version, success FROM dbo.flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank")) {
            assertTrue(result.next()); assertEquals("1", result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("2", result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("3",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("4",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("5",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("6",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("7",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("8",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("9",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("10",result.getString(1)); assertTrue(result.getBoolean(2)); assertTrue(result.next()); assertEquals("11",result.getString(1)); assertTrue(result.getBoolean(2)); assertFalse(result.next());
        }
        assertTrue(users().findAll().isEmpty());
        try(var c=connection();var statement=c.createStatement();var result=statement.executeQuery("SELECT name FROM sys.tables")) {
            var tables=new HashSet<String>(); while(result.next()) tables.add(result.getString(1));
            assertEquals(Set.of("usuario","cliente","operacion","historial_cambio","venta","ajuste","cobranza","pago","aplicacion_pago","reversion_pago","compensacion_aplicacion","flyway_schema_history"),tables);
        }
    }
    @Test @Order(2) void bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt() {
        context.getBean(PrimerAdministradorService.class).crear("Administrador de prueba", "Admin.Test", password);
        assertThrows(IllegalStateException.class, () -> context.getBean(PrimerAdministradorService.class)
                .crear("Otro", "otro.admin", password));
        var administrator = users().findByUsername("admin.test").orElseThrow();
        assertEquals(RolUsuario.ADMINISTRADOR, administrator.getRol());
        assertNotEquals(password, administrator.getPasswordHash());
        assertTrue(administrator.getPasswordHash().startsWith("$2a$12$"));
        assertTrue(context.getBean(PasswordEncoder.class).matches(password, administrator.getPasswordHash()));
        assertNotNull(administrator.getCreadoEn()); assertNotNull(administrator.getVersion());
        users().saveAndFlush(Usuario.builder().nombre("Vendedor de prueba").username("seller.test")
                .passwordHash(context.getBean(PasswordEncoder.class).encode(password))
                .rol(RolUsuario.VENDEDOR).activo(true).build());
        users().saveAndFlush(Usuario.builder().nombre("Inactivo").username("inactive.test")
                .passwordHash(context.getBean(PasswordEncoder.class).encode(password))
                .rol(RolUsuario.VENDEDOR).activo(false).build());
    }
    @Test @Order(3) void correctIncorrectMissingAndInactiveAuthentication() throws Exception {
        assertEquals(200, get("/api/auth/me", "ADMIN.TEST", password).statusCode());
        assertEquals(200, get("/api/auth/me", "seller.test", password).statusCode());
        assertEquals(401, get("/api/auth/me", "admin.test", "incorrecta").statusCode());
        assertEquals(401, get("/api/auth/me", "inactive.test", password).statusCode());
        assertEquals(401, get("/api/auth/me", null, null).statusCode());
        String body = get("/api/auth/me", "admin.test", password).body();
        assertFalse(body.contains("password")); assertFalse(body.contains("$2"));
    }
    @Test @Order(4) void administratorAllowedSellerDeniedAndCsrfRequired() throws Exception {
        assertEquals(200, get("/api/admin/usuarios", "admin.test", password).statusCode());
        assertEquals(403, get("/api/admin/usuarios", "seller.test", password).statusCode());
        String body = json.writeValueAsString(Map.of("nombre", "Nuevo", "username", "new.seller", "password", password));
        assertEquals(403, post(body, "admin.test", false).statusCode());
        assertEquals(403, post(body, "seller.test", true).statusCode());
        assertEquals(201, post(body, "admin.test", true).statusCode());
        assertEquals(RolUsuario.VENDEDOR, users().findByUsername("new.seller").orElseThrow().getRol());
        assertEquals(409, post(body, "admin.test", true).statusCode());
    }
    @Test @Order(5) void arbitraryAdministratorRoleAndInvalidInputAreRejected() throws Exception {
        String escalation = json.writeValueAsString(Map.of("nombre", "Admin", "username", "evil.admin",
                "password", password, "rol", "ADMINISTRADOR"));
        assertEquals(400, post(escalation, "admin.test", true).statusCode());
        assertFalse(users().existsByUsername("evil.admin"));
        assertEquals(400, post("{\"nombre\":\"\",\"username\":\"x\",\"password\":\"short\"}", "admin.test", true).statusCode());
    }
    @Test @Order(6) void legacyFinancialEndpointsAndServicesAreAbsent() throws Exception {
        assertFalse(context.containsBean("ajusteServiceImpl"));
        var mappings = context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);
        assertTrue(mappings.getHandlerMethods().values().stream().allMatch(handler ->
                handler.getBeanType().equals(com.lionsun.identidad.controller.UsuarioController.class)
                || handler.getBeanType().equals(com.lionsun.clientes.controller.ClienteController.class)
                || handler.getBeanType().equals(com.lionsun.configuracion.ControladorFrontend.class)
                || Set.of(com.lionsun.guias.controller.GuiaController.class,
                    com.lionsun.guias.controller.AnulacionGuiaController.class,
                    com.lionsun.cobranzas.controller.CobranzaController.class,
                    com.lionsun.cobranzas.controller.CreditoController.class,
                    com.lionsun.cobranzas.controller.ReversionPagoController.class,
                    com.lionsun.operaciones.controller.ResumenAdministrativoController.class,
                    com.lionsun.operaciones.controller.ReporteVentasController.class,
                    com.lionsun.operaciones.controller.ReporteDeudoresController.class,
                    com.lionsun.operaciones.controller.ReporteCobranzasController.class,
                    com.lionsun.operaciones.controller.MovimientosGuiasClienteController.class,
                    com.lionsun.operaciones.controller.BodySecretController.class).contains(handler.getBeanType())
                || handler.getBeanType().getName().startsWith("org.springframework.boot.")));
        for (Class<?> type : List.of(com.lionsun.cobranzas.repository.PagoRepository.class,
                com.lionsun.cobranzas.repository.AplicacionPagoRepository.class,
                com.lionsun.cobranzas.service.AplicacionCreditoService.class,
                com.lionsun.cobranzas.service.PagoService.class))
            assertEquals(1,context.getBeansOfType(type).size());
        for (String path : List.of("/api/ventas", "/api/pagos", "/api/ajustes", "/api/aplicaciones-pago",
                "/ventas", "/pagos", "/api/usuarios"))
            assertEquals(403, get(path, "admin.test", password).statusCode());
    }
    @Test @Order(6) void identidadPreservaContratoBytesUtf8YPermisosPorInterfaz() throws Exception {
        var service = context.getBean(com.lionsun.identidad.service.UsuarioService.class);
        var security = org.springframework.security.core.context.SecurityContextHolder.getContext();
        try {
            security.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                    "seller.test", "unused", org.springframework.security.core.authority.AuthorityUtils
                            .createAuthorityList("ROLE_VENDEDOR")));
            assertThrows(org.springframework.security.access.AccessDeniedException.class, service::listar);
            assertThrows(org.springframework.security.access.AccessDeniedException.class,
                    () -> service.crearVendedor(new com.lionsun.identidad.dto.CrearVendedorRequest(
                            "Prueba", "forbidden.seller", password)));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        long before = users().count();
        String overBytes = json.writeValueAsString(Map.of("nombre", "Prueba", "username", "bytes.rejected",
                "password", "\u00e1".repeat(37)));
        var invalid = post(overBytes, "admin.test", true);
        assertEquals(400, invalid.statusCode());
        assertEquals(json.readTree("{\"error\":\"Solicitud inválida\"}"), json.readTree(invalid.body()));
        assertEquals(before, users().count());
        String accepted = json.writeValueAsString(Map.of("nombre", "  Prueba  ", "username", "BYTES.SELLER",
                "password", "\u00e1".repeat(36)));
        var created = post(accepted, "admin.test", true);
        assertEquals(201, created.statusCode());
        var fields = new HashSet<String>();
        json.readTree(created.body()).propertyNames().forEach(fields::add);
        assertEquals(Set.of("id", "nombre", "username", "rol", "activo"), fields);
        assertEquals("Prueba", json.readTree(created.body()).get("nombre").asText());
        assertEquals("bytes.seller", json.readTree(created.body()).get("username").asText());
        assertFalse(created.body().contains("password"));
        assertFalse(created.body().contains("$2"));
        var user = users().findByUsername("bytes.seller").orElseThrow();
        assertTrue(user.getPasswordHash().startsWith("$2a$12$"));
        assertTrue(context.getBean(PasswordEncoder.class).matches("\u00e1".repeat(36), user.getPasswordHash()));
        assertNotNull(user.getCreadoEn());
        assertNull(user.getActualizadoEn());
        long version = user.getVersion();
        user.setNombre("Prueba actualizada");
        user = users().saveAndFlush(user);
        assertNotNull(user.getActualizadoEn());
        assertEquals(version + 1, user.getVersion());
    }
    @Test @Order(7) void driverRejectsAnyUnregisteredDestinationBeforeConnecting() {
        int before = ContainerOnlyDriver.CONNECTIONS.get();
        assertThrows(SQLException.class, () -> new ContainerOnlyDriver().connect("jdbc:sqlserver://unauthorized.invalid", new Properties()));
        assertThrows(SQLException.class, () -> new ContainerOnlyDriver().connect("jdbc:lionsun-test:unregistered", new Properties()));
        assertEquals(before, ContainerOnlyDriver.CONNECTIONS.get());
        assertEquals(capability, context.getEnvironment().getProperty("spring.datasource.url"));
        assertEquals(capability, context.getEnvironment().getProperty("spring.flyway.url"));
        var dataSource = context.getBean(HikariDataSource.class);
        assertEquals(ContainerOnlyDriver.class.getName(), dataSource.getDriverClassName());
        assertEquals(capability, dataSource.getJdbcUrl());
    }
    @Test @Order(6) void validacionPasswordNoSeRegistraYConservaHttp() throws Exception {
        var composite = context.getBean("handlerExceptionResolver",
                org.springframework.web.servlet.handler.HandlerExceptionResolverComposite.class);
        var original = new ArrayList<>(composite.getExceptionResolvers());
        assertEquals(1, context.getBeansOfType(ConfiguracionErroresValidacion.class).size());
        assertEquals(1, original.stream().filter(r -> r instanceof ResolverValidacionVendedor).count());
        int protectedIndex = java.util.stream.IntStream.range(0, original.size())
                .filter(i -> original.get(i) instanceof ResolverValidacionVendedor).findFirst().orElseThrow();
        assertEquals(org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver.class,
                original.get(protectedIndex + 1).getClass());

        String shortSecret = UUID.randomUUID().toString().substring(0, 8);
        String longSecret = UUID.randomUUID() + UUID.randomUUID().toString() + "synthetic";
        String validSecret = UUID.randomUUID().toString();
        String overBytes = "\u00e1".repeat(37);
        String acceptedBytes = "\u00e1".repeat(36);
        var markers = List.of(shortSecret, longSecret, validSecret, overBytes, acceptedBytes,
                "broken pipe", "connection reset by peer");
        var bodies = new ArrayList<String>();
        bodies.add(json.writeValueAsString(Map.of("nombre", "Prueba", "username", "security.invalid")));
        var withNull = new HashMap<String, Object>();
        withNull.put("nombre", "Prueba"); withNull.put("username", "security.invalid"); withNull.put("password", null);
        bodies.add(json.writeValueAsString(withNull));
        for (String secret : List.of(shortSecret, longSecret, "broken pipe"))
            bodies.add(json.writeValueAsString(Map.of("nombre", "Prueba", "username", "security.invalid", "password", secret)));
        bodies.add(json.writeValueAsString(Map.of("nombre", " ", "username", "x", "password", shortSecret)));
        bodies.add(json.writeValueAsString(Map.of("nombre", " ", "username", "security.invalid", "password", validSecret)));
        bodies.add(json.writeValueAsString(Map.of("nombre", "Prueba", "username", "x", "password", validSecret)));
        bodies.add(json.writeValueAsString(Map.of("nombre", " ", "username", "security.invalid", "password", "connection reset by peer")));
        bodies.add(json.writeValueAsString(Map.of("nombre", "Prueba", "username", "security.invalid", "password", overBytes)));

        // Referencia HTTP con el resolver estándar, en este servidor y sin desactivar seguridad.
        // Solo se apaga su categoría durante la referencia para no emitir el defecto conocido.
        var baselineLogger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(
                org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver.class);
        Level previous = baselineLogger.getLevel();
        var baseline = new ArrayList<HttpResponse<String>>();
        long before = users().count();
        try {
            baselineLogger.setLevel(Level.OFF);
            composite.setExceptionResolvers(original.stream().filter(r -> !(r instanceof ResolverValidacionVendedor)).toList());
            for (String body : bodies) baseline.add(post(body, "admin.test", true));
        } finally {
            composite.setExceptionResolvers(original);
            baselineLogger.setLevel(previous);
        }
        assertEquals(before, users().count());
        for (Level level : List.of(Level.WARN, Level.DEBUG)) {
            try (var logs = new CapturaLogs(level)) {
                for (int i = 0; i < bodies.size(); i++) {
                    var actual = post(bodies.get(i), "admin.test", true);
                    assertEquals(400, actual.statusCode());
                    assertEquals(baseline.get(i).statusCode(), actual.statusCode());
                    var expectedJson = (tools.jackson.databind.node.ObjectNode) json.readTree(baseline.get(i).body());
                    var actualJson = (tools.jackson.databind.node.ObjectNode) json.readTree(actual.body());
                    if (expectedJson.has("timestamp")) {
                        assertTrue(actualJson.has("timestamp"));
                        assertTrue(actualJson.get("timestamp").isString());
                    }
                    expectedJson.remove("timestamp"); actualJson.remove("timestamp");
                    // No se imprime el cuerpo si falla: podría contener un marcador sensible.
                    assertTrue(expectedJson.equals(actualJson), "Cambió el contrato JSON de validación");
                    var expectedHeaders = new TreeMap<>(baseline.get(i).headers().map());
                    var actualHeaders = new TreeMap<>(actual.headers().map());
                    expectedHeaders.remove("date"); actualHeaders.remove("date");
                    assertTrue(expectedHeaders.equals(actualHeaders), "Cambiaron las cabeceras de validación");
                    for (String marker : markers) assertFalse(actual.body().contains(marker), "Respuesta con marcador sensible");
                }
                assertEquals(before, users().count());
                assertTrue(logs.contiene("password"));
                assertTrue(logs.contiene("Size"));
                assertTrue(logs.contiene("NotNull"));
                assertTrue(logs.contiene("nombre"));
                assertTrue(logs.contiene("NotBlank"));
                assertTrue(logs.contiene("username"));
                assertTrue(logs.contiene("Pattern"));
                logs.verificarAusencia(markers);
            }
        }
        try (var logs = new CapturaLogs(Level.DEBUG)) {
            String body = json.writeValueAsString(Map.of("nombre", "Prueba segura", "username", "security.valid", "password", acceptedBytes));
            var created = post(body, "admin.test", true);
            assertEquals(201, created.statusCode());
            assertFalse(created.body().contains("password"));
            assertFalse(created.body().contains("$2"));
            assertFalse(created.body().contains(acceptedBytes));
            assertEquals(200, get("/api/auth/me", "security.valid", acceptedBytes).statusCode());
            assertEquals(RolUsuario.VENDEDOR, users().findByUsername("security.valid").orElseThrow().getRol());
            logs.verificarAusencia(markers);
        }
    }
    @Test @Order(20) void secondBootPreservesUsersAndDoesNotRecreateTables() throws Exception {
        int customerCount=scalar("SELECT COUNT(*) FROM dbo.cliente"), operationCount=scalar("SELECT COUNT(*) FROM dbo.operacion"), historyCount=scalar("SELECT COUNT(*) FROM dbo.historial_cambio");
        String customerBefore=get("/api/clientes/"+customerId,"seller.test",password).body();
        long count = users().count(); int id = users().findByUsername("admin.test").orElseThrow().getId();
        context.close(); context = null; boot();
        assertEquals(customerCount,scalar("SELECT COUNT(*) FROM dbo.cliente"));
        assertEquals(operationCount,scalar("SELECT COUNT(*) FROM dbo.operacion"));
        assertEquals(historyCount,scalar("SELECT COUNT(*) FROM dbo.historial_cambio"));
        assertEquals(customerBefore,get("/api/clientes/"+customerId,"seller.test",password).body());
        assertEquals(originalCustomerReceipt,customer("POST","/api/clientes","{\"nombre\":\"Niño Álvarez\"}","seller.test","create-one",true).body());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE version='2' AND success=1"));
        assertEquals(count, users().count()); assertEquals(id, users().findByUsername("admin.test").orElseThrow().getId());
        assertEquals(200, get("/api/auth/me", "admin.test", password).statusCode());
        try (var connection = connection(); var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE version='1' AND success=1")) {
            assertTrue(result.next()); assertEquals(1, result.getInt(1));
        }
        String serverDetails;
        try(var c=connection();var s=c.createStatement();var r=s.executeQuery("SELECT CONCAT(CONVERT(varchar(128),SERVERPROPERTY('ProductVersion')),' / ',CONVERT(varchar(128),SERVERPROPERTY('Edition')),' / ',CONVERT(varchar(128),DATABASEPROPERTYEX(DB_NAME(),'Collation')))")) {
            assertTrue(r.next()); serverDetails=r.getString(1);
        }
        Files.writeString(Path.of("target/f2-auth-report.txt"), "database=owned disposable SQL Server\n"
                + "server=" + serverDetails + "\n" + "flyway=V1,V2; hibernate=validate; secondBoot=OK\nconnectionsViaGuard="
                + ContainerOnlyDriver.CONNECTIONS.get() + "\nlegacyEndpoints=INACTIVE\n");
    }

    @Test @Order(7) void registroGuiasAtomicoIdempotenteYAutorizado() throws Exception {
        var created=customer("POST","/api/clientes","{\"nombre\":\"Cliente guias\"}","seller.test","f31-client",true);
        assertEquals(201,created.statusCode());
        int cliente=json.readTree(created.body()).get("cliente").get("id").asInt();
        String body="{\"clienteId\":"+cliente+",\"numeroGuia\":\"000321\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":12,\"importeTotal\":120.50,\"observaciones\":\"Entrega fisica\"}";
        var ok=customer("POST","/api/guias",body,"seller.test","f31-one",true);
        assertEquals(201,ok.statusCode());
        var guia=json.readTree(ok.body()).get("guia");
        assertEquals("000321",guia.get("numeroGuia").asText());
        assertEquals(12,guia.get("cantidadDocenas").asInt());
        assertEquals("Entrega fisica",guia.get("observaciones").asText());
        assertEquals("NUEVA",guia.get("origen").asText());
        assertFalse(ok.body().contains("precioPromedio"));
        assertEquals(0,new java.math.BigDecimal("120.50").compareTo(guia.get("saldoInicial").decimalValue()));
        assertEquals(201,customer("POST","/api/guias",body,"seller.test","f31-one",true).statusCode());
        assertEquals(ok.body(),customer("POST","/api/guias",body,"seller.test","f31-one",true).body());
        assertEquals(409,customer("POST","/api/guias",body.replace("120.50","121.50"),"seller.test","f31-one",true).statusCode());
        assertEquals(409,customer("POST","/api/guias",body,"seller.test","f31-duplicate",true).statusCode());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.venta"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE venta_id IS NOT NULL"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE venta_id IS NOT NULL AND JSON_VALUE(despues_json,'$.observaciones')='Entrega fisica' AND JSON_VALUE(despues_json,'$.cantidadDocenas')='12'"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste a JOIN dbo.venta v ON v.id=a.venta_id WHERE a.tipo='INICIAL' AND a.monto=120.50 AND a.cliente_id=v.cliente_id AND a.operacion_id=v.operacion_alta_id"));
        for(String cantidad:List.of("0","-1","null","1.5","1.0","\"2\"","2147483648"))
            assertEquals(400,customer("POST","/api/guias",body.replace("\"cantidadDocenas\":12","\"cantidadDocenas\":"+cantidad),"seller.test","f31-invalid",true).statusCode());
        assertEquals(400,customer("POST","/api/guias",body.replace("\"cantidadDocenas\":12,",""),"seller.test","f31-invalid",true).statusCode());
        for(String numero:List.of("123","１２３４５６","000321 ","1234567"))
            assertEquals(400,customer("POST","/api/guias",body.replace("000321",numero),"seller.test","f31-invalid",true).statusCode());
        for(String importe:List.of("0","-1","1.001","100000000000000000.00"))
            assertEquals(400,customer("POST","/api/guias",body.replace("120.50",importe),"seller.test","f31-invalid",true).statusCode());
        assertEquals(400,customer("POST","/api/guias",body.replace("2026-01-01","2999-01-01"),"seller.test","f31-invalid",true).statusCode());
        assertEquals(403,customer("POST","/api/guias",body,"seller.test","f31-csrf",false).statusCode());
        int seller=users().findByUsername("seller.test").orElseThrow().getId();
        String selected=body.substring(0,body.length()-1)+",\"vendedorId\":"+seller+"}";
        assertEquals(403,customer("POST","/api/guias",selected,"seller.test","f31-other",true).statusCode());
        assertEquals(201,customer("POST","/api/guias",selected.replace("000321","000124"),"admin.test","f31-admin",true).statusCode());
        assertEquals(201,customer("POST","/api/guias",body.replace("000321","000125"),"admin.test","f31-self",true).statusCode());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.venta v JOIN dbo.operacion o ON o.id=v.operacion_alta_id JOIN dbo.usuario u ON u.id=o.actor_id WHERE v.numero_guia='000124' AND v.vendedor_id="+seller+" AND u.username='admin.test'"));
        int inactive=users().findByUsername("inactive.test").orElseThrow().getId();
        assertEquals(403,customer("POST","/api/guias",selected.replace("\"vendedorId\":"+seller,"\"vendedorId\":"+inactive),"admin.test","f31-inactive-seller",true).statusCode());
        assertEquals(400,get("/api/guias","seller.test",password).statusCode());

        for(String table:List.of("venta","ajuste","historial_cambio","operacion")) {
            int ventas=scalar("SELECT COUNT(*) FROM dbo.venta"), ajustes=scalar("SELECT COUNT(*) FROM dbo.ajuste");
            int operations=scalar("SELECT COUNT(*) FROM dbo.operacion"), entries=scalar("SELECT COUNT(*) FROM dbo.historial_cambio");
            String check=table.equals("venta")?"numero_guia <> '000199'":table.equals("ajuste")?"monto <> 120.50":
                table.equals("historial_cambio")?"venta_id IS NULL":"tipo <> 'REGISTRAR_GUIA' OR recibo_json='{}'";
            try(var c=connection();var s=c.createStatement()) {s.execute("ALTER TABLE dbo."+table+" WITH NOCHECK ADD CONSTRAINT ck_f31_failure CHECK ("+check+")");}
            try {
                var failure=customer("POST","/api/guias",body.replace("000321","000199"),"seller.test","f31-failure-"+table,true);
                assertEquals(500,failure.statusCode());
                assertEquals("",failure.body());
                assertEquals(ventas,scalar("SELECT COUNT(*) FROM dbo.venta"));
                assertEquals(ajustes,scalar("SELECT COUNT(*) FROM dbo.ajuste"));
                assertEquals(operations,scalar("SELECT COUNT(*) FROM dbo.operacion"));
                assertEquals(entries,scalar("SELECT COUNT(*) FROM dbo.historial_cambio"));
            } finally {try(var c=connection();var s=c.createStatement()) {s.execute("ALTER TABLE dbo."+table+" DROP CONSTRAINT ck_f31_failure");}}
        }
        String race=body.replace("000321","000180");
        var first=customerRequest("POST","/api/guias",race,"seller.test","f31-race-a",true);
        var second=customerRequest("POST","/api/guias",race,"admin.test","f31-race-b",true);
        var responses=competing(first,second,"SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK) WHERE id="+cliente);
        var statuses=new ArrayList<>(responses.stream().map(HttpResponse::statusCode).toList());
        Collections.sort(statuses); assertEquals(List.of(201,409),statuses);
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.venta WHERE numero_guia='000180'"));
        assertEquals(201,customer("POST","/api/guias",body.replace("000321","000199"),"seller.test","f31-failure-operacion",true).statusCode());
        var before=json.readTree(get("/api/clientes/"+cliente,"seller.test",password).body());
        String state="{\"version\":"+before.get("version").asLong()+",\"activo\":false,\"motivo\":\"Prueba inactivo\"}";
        assertEquals(200,customer("PATCH","/api/clientes/"+cliente+"/estado",state,"admin.test","f31-disable",true).statusCode());
        assertEquals(409,customer("POST","/api/guias",body.replace("000321","000200"),"seller.test","f31-disabled",true).statusCode());
        assertFalse(context.containsBean("ajusteServiceImpl"));
        assertEquals(1,context.getBeansOfType(com.lionsun.cobranzas.repository.PagoRepository.class).size());
    }

    @Test @Order(21) void consultasIndividualesGuias() throws Exception {
        var created=customer("POST","/api/clientes","{\"nombre\":\"Cliente consulta\"}","seller.test","consulta-cliente",true);
        assertEquals(201,created.statusCode());
        int cliente=json.readTree(created.body()).get("cliente").get("id").asInt();
        String body="{\"clienteId\":"+cliente+",\"numeroGuia\":\"000123\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":123.45}";
        // Administrador responsable, lectura posterior por vendedor distinto.
        var alta=customer("POST","/api/guias",body,"admin.test","consulta-guia",true);
        assertEquals(201,alta.statusCode());
        int id=json.readTree(alta.body()).get("guia").get("id").asInt();
        String path="/api/guias/"+id;
        var byId=get(path,"seller.test",password);
        assertEquals(200,byId.statusCode());
        assertEquals(byId.body(),get("/api/guias?numero=000123","seller.test",password).body());
        assertEquals(byId.body(),get(path,"admin.test",password).body());
        assertEquals("000123",json.readTree(byId.body()).get("numeroGuia").asText());
        assertEquals(0,new java.math.BigDecimal("123.45").compareTo(json.readTree(byId.body()).get("importeInicial").decimalValue()));
        assertEquals(401,get(path,null,null).statusCode());
        assertEquals(401,get("/api/guias?numero=000123",null,null).statusCode());
        assertEquals(401,get(path,"inactive.test",password).statusCode());
        assertEquals(400,get("/api/guias?numero=123","seller.test",password).statusCode());
        assertEquals(404,get("/api/guias/2147483647","seller.test",password).statusCode());
        assertEquals(404,get("/api/guias?numero=999999","seller.test",password).statusCode());
        // Corromper solo la base efímera para comprobar que el recibo no es fuente de lectura.
        try(var c=connection();var s=c.createStatement()) {
            s.execute("DELETE FROM dbo.ajuste WHERE venta_id="+id);
        }
        var missing=get(path,"seller.test",password);
        assertEquals(500,missing.statusCode());
        assertFalse(missing.body().contains("SELECT"));
        assertFalse(missing.body().contains("Exception"));
        try(var c=connection();var s=c.createStatement()) {
            s.execute("DROP INDEX uq_ajuste_inicial ON dbo.ajuste");
            try {
                s.execute("INSERT INTO dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) SELECT id,cliente_id,operacion_alta_id,'INICIAL',222.22,fecha_entrega,1 FROM dbo.venta WHERE id="+id);
                var current=get(path,"seller.test",password);
                assertEquals(200,current.statusCode());
                assertEquals(0,new java.math.BigDecimal("222.22").compareTo(json.readTree(current.body()).get("saldoInicial").decimalValue()));
                s.execute("INSERT INTO dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) SELECT id,cliente_id,operacion_alta_id,'INICIAL',222.22,fecha_entrega,2 FROM dbo.venta WHERE id="+id);
                assertEquals(500,get("/api/guias?numero=000123","seller.test",password).statusCode());
            } finally {
                s.execute("DELETE FROM dbo.ajuste WHERE venta_id="+id+" AND secuencia=2");
                s.execute("CREATE UNIQUE INDEX uq_ajuste_inicial ON dbo.ajuste(venta_id) WHERE tipo='INICIAL'");
            }
        }
    }

    @Test @Order(22) void listadoGuiasPorCliente() throws Exception {
        var created=customer("POST","/api/clientes","{\"nombre\":\"Cliente listado\"}","seller.test","list-client",true);
        assertEquals(201,created.statusCode());
        int cliente=json.readTree(created.body()).get("cliente").get("id").asInt();
        String path="/api/clientes/"+cliente+"/guias";
        assertTrue(json.readTree(get(path,"seller.test",password).body()).get("content").isEmpty());
        var ids=new ArrayList<Integer>();
        for(int i=0;i<3;i++) {
            String body="{\"clienteId\":"+cliente+",\"numeroGuia\":\"70000"+i+"\",\"fechaEntrega\":\"2026-01-0"+(i==0?1:2)+"\",\"cantidadDocenas\":2,\"importeTotal\":123.45}";
            var response=customer("POST","/api/guias",body,"admin.test","list-guide-"+i,true);
            assertEquals(201,response.statusCode());ids.add(json.readTree(response.body()).get("guia").get("id").asInt());
        }
        var first=get(path+"?page=0&size=2","seller.test",password);
        assertEquals(200,first.statusCode());
        var page=json.readTree(first.body());
        assertEquals(2,page.get("content").size());assertTrue(page.get("hasNext").asBoolean());
        assertEquals(ids.get(2).intValue(),page.get("content").get(0).get("id").asInt());
        assertEquals(ids.get(1).intValue(),page.get("content").get(1).get("id").asInt());
        assertEquals(0,new java.math.BigDecimal("123.45").compareTo(page.get("content").get(0).get("importeInicial").decimalValue()));
        var last=json.readTree(get(path+"?page=1&size=2","admin.test",password).body());
        assertEquals(ids.get(0).intValue(),last.get("content").get(0).get("id").asInt());assertFalse(last.get("hasNext").asBoolean());
        assertTrue(json.readTree(get(path+"?page=2&size=2","seller.test",password).body()).get("content").isEmpty());
        assertEquals(20,json.readTree(get(path,"seller.test",password).body()).get("size").asInt());
        assertEquals(401,get(path,null,null).statusCode());
        assertEquals(401,get(path,"inactive.test",password).statusCode());
        assertEquals(404,get("/api/clientes/2147483647/guias","seller.test",password).statusCode());
        for(String query:List.of("?page=-1","?size=0","?size=101","?page=x"))
            assertEquals(400,get(path+query,"seller.test",password).statusCode());
        assertEquals(200,customer("PATCH","/api/clientes/"+cliente+"/estado","{\"version\":0,\"activo\":false,\"motivo\":\"Prueba listado\"}","admin.test","list-disable",true).statusCode());
        assertEquals(first.body(),get(path+"?page=0&size=2","seller.test",password).body());
        assertEquals(200,get("/api/guias/"+ids.get(0),"seller.test",password).statusCode());
        assertEquals(200,get("/api/guias?numero=700000","seller.test",password).statusCode());
        try(var c=connection();var s=c.createStatement()) {
            s.execute("DELETE FROM dbo.ajuste WHERE venta_id="+ids.get(0));
            assertEquals(500,get(path,"seller.test",password).statusCode());
            s.execute("INSERT INTO dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) SELECT id,cliente_id,operacion_alta_id,'INICIAL',123.45,fecha_entrega,1 FROM dbo.venta WHERE id="+ids.get(0));
            s.execute("DROP INDEX uq_ajuste_inicial ON dbo.ajuste");
            try {
                s.execute("INSERT INTO dbo.ajuste(venta_id,cliente_id,operacion_id,tipo,monto,fecha_efectiva,secuencia) SELECT id,cliente_id,operacion_alta_id,'INICIAL',123.45,fecha_entrega,2 FROM dbo.venta WHERE id="+ids.get(0));
                assertEquals(500,get(path,"seller.test",password).statusCode());
            } finally {
                s.execute("DELETE FROM dbo.ajuste WHERE venta_id="+ids.get(0)+" AND secuencia=2");
                s.execute("CREATE UNIQUE INDEX uq_ajuste_inicial ON dbo.ajuste(venta_id) WHERE tipo='INICIAL'");
            }
        }
    }

    @Test @Order(23) void correccionBasicaGuiasAuditada() throws Exception {
        var created=customer("POST","/api/clientes","{\"nombre\":\"Cliente correccion\"}","seller.test","corr-client",true);
        assertEquals(201,created.statusCode());
        int cliente=json.readTree(created.body()).get("cliente").get("id").asInt();
        String body="{\"clienteId\":"+cliente+",\"numeroGuia\":\"800001\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":123.45}";
        var alta=customer("POST","/api/guias",body,"seller.test","corr-alta",true);
        assertEquals(201,alta.statusCode());
        int id=json.readTree(alta.body()).get("guia").get("id").asInt();
        String path="/api/guias/"+id;
        String change="{\"version\":0,\"motivo\":\"Docenas correctas\",\"cantidadDocenas\":3}";
        assertEquals(403,customer("PATCH",path,change,"seller.test","corr-no-csrf",false).statusCode());
        var corrected=customer("PATCH",path,change,"seller.test","corr-one",true);
        assertEquals(200,corrected.statusCode());
        assertEquals(1,json.readTree(corrected.body()).get("guia").get("version").asLong());
        assertEquals(corrected.body(),customer("PATCH",path,change,"seller.test","corr-one",true).body());
        assertEquals(409,customer("PATCH",path,change.replace(":3}",":4}"),"seller.test","corr-one",true).statusCode());
        assertEquals(409,customer("PATCH",path,change.replace(":3}",":4}"),"seller.test","corr-stale",true).statusCode());
        assertEquals(400,customer("PATCH",path,change.replace("\"version\":0","\"version\":1"),"seller.test","corr-no-effect",true).statusCode());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id WHERE h.venta_id="+id+" AND o.tipo='CORREGIR_GUIA_BASICA' AND o.motivo=N'Docenas correctas' AND JSON_VALUE(h.antes_json,'$.cantidadDocenas')='2' AND JSON_VALUE(h.despues_json,'$.cantidadDocenas')='3'"));
        var other=customer("POST","/api/guias",body.replace("800001","800002"),"admin.test","corr-other",true);
        assertEquals(201,other.statusCode());
        int otherId=json.readTree(other.body()).get("guia").get("id").asInt();
        assertEquals(403,customer("PATCH","/api/guias/"+otherId,change,"seller.test","corr-forbidden",true).statusCode());
        String date="{\"version\":1,\"motivo\":\"Entrega correcta\",\"fechaEntrega\":\"2026-01-02\",\"observaciones\":\"Texto nuevo\"}";
        assertEquals(200,customer("PATCH",path,date,"admin.test","corr-date",true).statusCode());
        assertEquals(200,customer("PATCH",path,"{\"version\":2,\"motivo\":\"Limpiar\",\"observaciones\":null}","seller.test","corr-clear",true).statusCode());
        var current=json.readTree(get(path,"seller.test",password).body());
        assertTrue(current.get("observaciones").isNull());assertEquals(3,current.get("cantidadDocenas").asInt());
        assertEquals("2026-01-02",current.get("fechaEntrega").asText());
        for(String invalid:List.of(
          "{\"version\":3,\"motivo\":\"vacio\"}",
          "{\"version\":3,\"cantidadDocenas\":4}",
          "{\"motivo\":\"sin version\",\"cantidadDocenas\":4}",
          "{\"version\":3,\"motivo\":\" \",\"cantidadDocenas\":4}",
          "{\"version\":3,\"motivo\":\"nulo\",\"cantidadDocenas\":null}",
          "{\"version\":3,\"motivo\":\"nulo\",\"fechaEntrega\":null}",
          "{\"version\":3,\"motivo\":\"fraccion\",\"cantidadDocenas\":1.5}",
          "{\"version\":3,\"motivo\":\"negativo\",\"cantidadDocenas\":0}",
          "{\"version\":3,\"motivo\":\"futuro\",\"fechaEntrega\":\"2999-01-01\"}",
          "{\"version\":3,\"motivo\":\"importe\",\"importeTotal\":1}"))
            assertEquals(400,customer("PATCH",path,invalid,"seller.test","corr-invalid",true).statusCode());
        assertEquals(404,customer("PATCH","/api/guias/2147483647",change,"admin.test","corr-missing",true).statusCode());
        int ops=scalar("SELECT COUNT(*) FROM dbo.operacion"),history=scalar("SELECT COUNT(*) FROM dbo.historial_cambio");
        try(var c=connection();var s=c.createStatement()) {
            s.execute("ALTER TABLE dbo.historial_cambio WITH NOCHECK ADD CONSTRAINT ck_corr_failure CHECK (venta_id<>"+id+" OR venta_id IS NULL)");
            try {
                assertEquals(500,customer("PATCH",path,change.replace("\"version\":0","\"version\":3").replace(":3}",":4}"),"seller.test","corr-rollback",true).statusCode());
                assertEquals(ops,scalar("SELECT COUNT(*) FROM dbo.operacion"));
                assertEquals(history,scalar("SELECT COUNT(*) FROM dbo.historial_cambio"));
                assertEquals(current,getJsonGuia(path));
            } finally {s.execute("ALTER TABLE dbo.historial_cambio DROP CONSTRAINT ck_corr_failure");}
        }
        assertEquals(200,customer("PATCH",path,change.replace("\"version\":0","\"version\":3").replace(":3}",":4}"),"seller.test","corr-rollback",true).statusCode());
        var one=customerRequest("PATCH",path,"{\"version\":4,\"motivo\":\"Carrera A\",\"cantidadDocenas\":5}","seller.test","corr-race-a",true);
        var two=customerRequest("PATCH",path,"{\"version\":4,\"motivo\":\"Carrera B\",\"cantidadDocenas\":6}","admin.test","corr-race-b",true);
        var race=competing(one,two,"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+id);
        assertEquals(List.of(200,409),race.stream().map(HttpResponse::statusCode).sorted().toList());
        assertEquals(2,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id IN ("+id+","+otherId+")"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+id+" AND monto=123.45 AND fecha_efectiva='2026-01-01'"));
        assertEquals(5,getJsonGuia(path).get("version").asLong());

    }
    private tools.jackson.databind.JsonNode getJsonGuia(String path) throws Exception {
        return json.readTree(get(path,"seller.test",password).body());
    }


    private String importeRequest(long version,String importe) {
        return "{\"version\":"+version+",\"motivo\":\"Correccion monetaria\",\"nuevoImporte\":"+importe+"}";
    }
    private void assertImportes(tools.jackson.databind.JsonNode guia,long version,String vigente) {
        assertEquals(version,guia.get("version").asLong());
        for(String campo:List.of("importeInicial","saldoInicial"))
            assertEquals(0,new java.math.BigDecimal("100.00").compareTo(guia.get(campo).decimalValue()));
        for(String campo:List.of("importeVigente","saldoPendiente"))
            assertEquals(0,new java.math.BigDecimal(vigente).compareTo(guia.get(campo).decimalValue()));
        assertEquals(2,guia.get("cantidadDocenas").asInt());
    }
    @Test @Order(24) void correccionMonetariaGuias() throws Exception {
        var created=customer("POST","/api/clientes","{\"nombre\":\"Cliente monetario\"}","seller.test","money-client",true);
        assertEquals(201,created.statusCode());
        int cliente=json.readTree(created.body()).get("cliente").get("id").asInt();
        String altaBody="{\"clienteId\":"+cliente+",\"numeroGuia\":\"810001\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":100.00}";
        var alta=customer("POST","/api/guias",altaBody,"seller.test","money-alta",true);
        assertEquals(201,alta.statusCode());
        int id=json.readTree(alta.body()).get("guia").get("id").asInt();
        String path="/api/guias/"+id, money=path+"/importe", change=importeRequest(0,"130.00");
        assertEquals(403,customer("PATCH",money,change,"seller.test","money-csrf",false).statusCode());
        assertEquals(400,customer("PATCH",money,change,"seller.test",null,true).statusCode());
        var inactive=customerRequest("PATCH",money,change,"inactive.test","money-inactive",true);
        assertEquals(401,client.send(inactive,HttpResponse.BodyHandlers.ofString()).statusCode());
        for(String invalid:List.of("0","-1","1.001","100000000000000000.00","null"))
            assertEquals(400,customer("PATCH",money,importeRequest(0,invalid),"seller.test","money-invalid",true).statusCode());
        for(String invalid:List.of("{\"nuevoImporte\":120,\"motivo\":\"x\"}","{\"version\":0,\"nuevoImporte\":120}","{\"version\":0,\"motivo\":\" \" ,\"nuevoImporte\":120}"))
            assertEquals(400,customer("PATCH",money,invalid,"seller.test","money-invalid",true).statusCode());
        assertEquals(400,customer("PATCH",money,importeRequest(0,"100"),"seller.test","money-no-effect",true).statusCode());
        assertEquals(404,customer("PATCH","/api/guias/2147483647/importe",change,"admin.test","money-missing",true).statusCode());
        var aumento=customer("PATCH",money,change,"seller.test","money-up",true);
        assertEquals(200,aumento.statusCode(),aumento.body());
        assertImportes(json.readTree(aumento.body()).get("guia"),1,"130");
        assertEquals(aumento.body(),customer("PATCH",money,importeRequest(0,"130.0"),"seller.test","money-up",true).body());
        assertEquals(409,customer("PATCH",money,importeRequest(0,"131"),"seller.test","money-up",true).statusCode());
        assertEquals(409,customer("PATCH",money,change,"seller.test","money-stale",true).statusCode());
        var baja=customer("PATCH",money,importeRequest(1,"90"),"admin.test","money-down",true);
        assertEquals(200,baja.statusCode(),baja.body());
        assertImportes(json.readTree(baja.body()).get("guia"),2,"90");
        assertImportes(getJsonGuia(path),2,"90");
        assertImportes(json.readTree(get("/api/guias?numero=810001","seller.test",password).body()),2,"90");
        assertImportes(json.readTree(get("/api/clientes/"+cliente+"/guias","seller.test",password).body()).get("content").get(0),2,"90");
        var basica=customer("PATCH",path,"{\"version\":2,\"motivo\":\"Texto\",\"observaciones\":\"Corregida\"}","seller.test","money-basic",true);
        assertEquals(200,basica.statusCode());assertImportes(json.readTree(basica.body()).get("guia"),3,"90");
        assertEquals(alta.body(),customer("POST","/api/guias",altaBody,"seller.test","money-alta",true).body());
        assertEquals(aumento.body(),customer("PATCH",money,change,"seller.test","money-up",true).body());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+id+" AND tipo='INICIAL' AND monto=100 AND fecha_efectiva='2026-01-01'"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+id+" AND tipo='CORRECCION_CARGO' AND monto=30"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+id+" AND tipo='CORRECCION_ABONO' AND monto=40"));
        String hoy=java.time.LocalDate.now(context.getBean(java.time.Clock.class).withZone(java.time.ZoneId.of("America/Lima"))).toString();
        assertEquals(2,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+id+" AND tipo<>'INICIAL' AND fecha_efectiva='"+hoy+"'"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id WHERE h.venta_id="+id+" AND o.tipo='CORREGIR_IMPORTE_GUIA' AND o.motivo=N'Correccion monetaria' AND o.actor_id="+users().findByUsername("seller.test").orElseThrow().getId()+" AND JSON_VALUE(h.antes_json,'$.importeVigente')=100.00 AND JSON_VALUE(h.despues_json,'$.importeVigente')=130.00"));
        var other=customer("POST","/api/guias",altaBody.replace("810001","810002"),"admin.test","money-other",true);
        int otherId=json.readTree(other.body()).get("guia").get("id").asInt();
        assertEquals(403,customer("PATCH","/api/guias/"+otherId+"/importe",change,"seller.test","money-denied",true).statusCode());
        // Restricciones temporales exclusivamente en esta base descartable.
        for(String table:List.of("historial_cambio","operacion")) {
            int ops=scalar("SELECT COUNT(*) FROM dbo.operacion"),hist=scalar("SELECT COUNT(*) FROM dbo.historial_cambio"),movs=scalar("SELECT COUNT(*) FROM dbo.ajuste");
            var antes=getJsonGuia(path);
            String check=table.equals("historial_cambio")?"venta_id<>"+id+" OR venta_id IS NULL":"recibo_json='{}' OR tipo<>'CORREGIR_IMPORTE_GUIA'";
            try(var c=connection();var st=c.createStatement()) {
                st.execute("ALTER TABLE dbo."+table+" WITH NOCHECK ADD CONSTRAINT ck_money_failure CHECK ("+check+")");
                try {
                    var fallo=customer("PATCH",money,importeRequest(3,"95"),"seller.test","money-rollback-"+table,true);
                    assertEquals(500,fallo.statusCode());assertEquals("",fallo.body());
                    assertEquals(ops,scalar("SELECT COUNT(*) FROM dbo.operacion"));assertEquals(hist,scalar("SELECT COUNT(*) FROM dbo.historial_cambio"));
                    assertEquals(movs,scalar("SELECT COUNT(*) FROM dbo.ajuste"));assertEquals(antes,getJsonGuia(path));
                } finally {st.execute("ALTER TABLE dbo."+table+" DROP CONSTRAINT ck_money_failure");}
            }
        }
        assertEquals(200,customer("PATCH",money,importeRequest(3,"95"),"seller.test","money-rollback-operacion",true).statusCode());
        var one=customerRequest("PATCH",money,importeRequest(4,"110"),"seller.test","money-race",true);
        var two=customerRequest("PATCH",path,"{\"version\":4,\"motivo\":\"Carrera basica\",\"observaciones\":\"Carrera\"}","admin.test","money-race-basic",true);
        var race=competing(one,two,"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+id);
        assertEquals(List.of(200,409),race.stream().map(HttpResponse::statusCode).sorted().toList());
        assertImportes(getJsonGuia(path),5,race.get(0).statusCode()==200?"110":"95");
        // Un escritor sin confirmar cambia versi?n y deuda. Cada GET debe esperar
        // y, tras rollback, devolver los datos confirmados, nunca una mezcla.
        var confirmado=getJsonGuia(path);
        for(String ruta:List.of(path,"/api/guias?numero=810001","/api/clientes/"+cliente+"/guias")) {
            try(var c=connection();var st=c.createStatement()) {
                c.setAutoCommit(false);
                st.executeUpdate("UPDATE dbo.venta SET version=version+1 WHERE id="+id);
                st.executeUpdate("UPDATE dbo.ajuste SET monto=101 WHERE venta_id="+id+" AND tipo='INICIAL'");
                var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).header("Cookie",cookieSesion("seller.test",password)).GET().build();
                var lectura=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
                boolean esperando=false;
                try {
                    long limite=System.nanoTime()+java.time.Duration.ofSeconds(10).toNanos();
                    while(System.nanoTime()<limite && !lectura.isDone()) {
                        try(var rs=st.executeQuery("SELECT COUNT(*) FROM sys.dm_exec_requests WHERE blocking_session_id=@@SPID AND wait_type LIKE 'LCK%'")) {
                            rs.next();if(rs.getInt(1)>0) {esperando=true;break;}
                        }
                        Thread.sleep(50);
                    }
                } finally {c.rollback();}
                assertTrue(esperando,"GET debe bloquearse ante escritura pendiente: "+ruta);
                var respuesta=lectura.get(20,java.util.concurrent.TimeUnit.SECONDS);
                assertEquals(200,respuesta.statusCode());
                var vista=json.readTree(respuesta.body());
                if(ruta.contains("/clientes/")) {
                    var contenido=vista.get("content");
                    for(int n=0;n<contenido.size();n++) if(contenido.get(n).get("id").asInt()==id) {vista=contenido.get(n);break;}
                }
                assertEquals(confirmado,vista);
            }
        }

    }


    @Test @Order(25) void lecturasGuiasRetienenBloqueoHastaLeerMovimientos() throws Exception {
        var clienteResponse=customer("POST","/api/clientes","{\"nombre\":\"Cliente locks\"}","seller.test","money-lock-client",true);
        assertEquals(201,clienteResponse.statusCode());
        int cliente=json.readTree(clienteResponse.body()).get("cliente").get("id").asInt();
        String alta="{\"clienteId\":"+cliente+",\"numeroGuia\":\"810010\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":100.00}";
        var creada=customer("POST","/api/guias",alta,"seller.test","money-lock-alta",true);
        assertEquals(201,creada.statusCode());
        int id=json.readTree(creada.body()).get("guia").get("id").asInt();
        var repository=context.getBean(com.lionsun.guias.repository.VentaRepository.class);
        var ajustes=context.getBean(com.lionsun.guias.repository.AjusteRepository.class);
        var jdbc=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        var transaction=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
        transaction.setReadOnly(true);
        for(int modo=0;modo<3;modo++) {
            final int lectura=modo;
            var request=customerRequest("PATCH","/api/guias/"+id+"/importe",importeRequest(modo,Integer.toString(110+modo)),"seller.test","money-lock-"+modo,true);
            java.util.concurrent.CompletableFuture<HttpResponse<String>> escritura=transaction.execute(status->{
                var venta=switch(lectura) {
                    case 0 -> repository.findById(id).orElseThrow();
                    case 1 -> repository.findByNumeroGuia("810010").orElseThrow();
                    default -> repository.findByClienteId(cliente,org.springframework.data.domain.PageRequest.of(0,20)).getContent().get(0);
                };
                assertEquals(lectura,venta.getVersion());
                int spid=jdbc.queryForObject("SELECT @@SPID",Integer.class);
                var future=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
                try {
                    boolean esperando=false;
                    long limite=System.nanoTime()+java.time.Duration.ofSeconds(10).toNanos();
                    while(System.nanoTime()<limite && !future.isDone()) {
                        if(scalar("SELECT COUNT(*) FROM sys.dm_exec_requests WHERE blocking_session_id="+spid+" AND wait_type LIKE 'LCK%'")>0) {esperando=true;break;}
                        Thread.sleep(50);
                    }
                    assertTrue(esperando,"La lectura debe retener el lock de Venta, modo="+lectura);
                    assertEquals(lectura+1,ajustes.movimientosPorVentas(List.of(id)).size());
                    assertFalse(future.isDone());
                    return future;
                } catch(Exception e) {throw new RuntimeException(e);}
            });
            var response=escritura.get(20,java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(200,response.statusCode(),response.body());
            assertImportes(json.readTree(response.body()).get("guia"),modo+1,Integer.toString(110+modo));
        }
    }

    private int customerId;
    private String originalCustomerReceipt;
    private HttpRequest customerRequest(String method,String path,String body,String username,String key,boolean csrf) throws Exception {
        String cookie=cookieSesion(username,password);
        var builder=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path))
            .header("Cookie",cookie).header("Content-Type","application/json")
            .method(method,HttpRequest.BodyPublishers.ofString(body));
        if(key!=null) builder.header("Idempotency-Key",key);
        if(csrf) {
            tools.jackson.databind.JsonNode token;
            if(cierreF6Activo) token=cierreF6Token(username);
            else try(var etapa=etapaPrueba("HTTP:GET:/api/auth/csrf")) {
                var respuesta=client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/auth/csrf"))
                    .header("Cookie",cookie).GET().build(),HttpResponse.BodyHandlers.ofString());
                assertEquals(200,respuesta.statusCode());
                token=json.readTree(respuesta.body());
            }
            builder.header(token.get("headerName").asText(),token.get("token").asText());
        }
        return builder.build();
    }
    private HttpResponse<String> customer(String method,String path,String body,String username,String key,boolean csrf) throws Exception {
        var request=customerRequest(method,path,body,username,key,csrf);
        if(cierreF6Activo)guardaEsperas.exigirSinEsperas(); // Nunca escribir después de un CSRF lento.
        HttpResponse<String> respuesta=null;
        long inicioHttp=System.nanoTime();
        try(var etapa=etapaPrueba("HTTP:"+method+":"+path)) {
            respuesta=client.send(request,HttpResponse.BodyHandlers.ofString());
        } finally { if(cierreFuncionalF6 && cierreF6Activo) cierreF6RegistrarHttp(method,path,respuesta,inicioHttp); }
        if(cierreF6Activo)guardaEsperas.exigirSinEsperas();
        return respuesta;
    }
    private int scalar(String query) throws Exception {
        if(cierreF6Activo) {
            guardaEsperas.exigirSinEsperas();int valor;
            try(var etapa=etapaPrueba("JDBC:scalar-cierre-F6");var c=connection();var s=c.createStatement();var r=s.executeQuery(query)) {
                assertTrue(r.next());valor=r.getInt(1);
            }
            guardaEsperas.exigirSinEsperas();return valor;
        }
        try(var c=connection();var s=c.createStatement();var r=s.executeQuery(query)) {
            assertTrue(r.next());return r.getInt(1);
        }
    }
    @Test @Order(8) void customersCrudPermissionsValidationAndCanonicalReplay() throws Exception {
        String base="{\"nombre\":\"  Niño Álvarez  \",\"documento\":null}";
        assertEquals(401,get("/api/clientes",null,null).statusCode());
        assertEquals(403,customer("POST","/api/clientes",base,"seller.test","no-csrf",false).statusCode());
        assertEquals(400,customer("POST","/api/clientes",base,"seller.test",null,true).statusCode());
        assertEquals(400,customer("POST","/api/clientes","{\"nombre\":\"   \"}","seller.test","bad-name",true).statusCode());
        assertEquals(400,customer("POST","/api/clientes","{\"nombre\":\""+"x".repeat(101)+"\"}","seller.test","long-name",true).statusCode());
        for(String field:List.of("documento","telefono","direccion")) {
            int length=field.equals("direccion")?151:21;
            String body=json.writeValueAsString(Map.of("nombre","Valido",field,"x".repeat(length)));
            assertEquals(400,customer("POST","/api/clientes",body,"seller.test","long-"+field,true).statusCode());
        }
        for(String injected:List.of("\"activo\":false","\"saldo\":10","\"actorId\":1")) {
            assertEquals(400,customer("POST","/api/clientes","{\"nombre\":\"X\","+injected+"}","seller.test","injected",true).statusCode());
        }
        var created=customer("POST","/api/clientes",base,"seller.test","create-one",true);
        assertEquals(201,created.statusCode(),created.body()); originalCustomerReceipt=created.body();
        var tree=json.readTree(created.body()); customerId=tree.get("cliente").get("id").asInt();
        assertEquals("Niño Álvarez",tree.get("cliente").get("nombre").asText());
        assertEquals(0,tree.get("cliente").get("version").asInt());
        assertEquals(201,customer("POST","/api/clientes","{\"documento\":\"\",\"nombre\":\"Niño Álvarez\"}","seller.test","create-one",true).statusCode());
        assertEquals(originalCustomerReceipt,customer("POST","/api/clientes",base,"seller.test","create-one",true).body());
        assertEquals(409,customer("POST","/api/clientes","{\"nombre\":\"Diferente\"}","seller.test","create-one",true).statusCode());
        assertEquals(200,get("/api/clientes/"+customerId,"admin.test",password).statusCode());
        assertEquals(200,get("/api/clientes","seller.test",password).statusCode());
        assertEquals(400,get("/api/clientes?size=101","seller.test",password).statusCode());
        assertEquals(404,get("/api/clientes/2147483647","seller.test",password).statusCode());
        assertEquals(405,customer("DELETE","/api/clientes/"+customerId,"{}","admin.test","delete",true).statusCode());
        String edit="{\"nombre\":\"Editado por otro vendedor\",\"documento\":\"repetido\",\"version\":0,\"motivo\":\"Correccion\"}";
        assertEquals(400,customer("PUT","/api/clientes/"+customerId,edit.replace("\"Correccion\"","\"\""),"new.seller","bad-reason",true).statusCode());
        assertEquals(200,customer("PUT","/api/clientes/"+customerId,edit,"new.seller","edit-one",true).statusCode());
        assertEquals(409,customer("PUT","/api/clientes/"+customerId,edit,"seller.test","stale",true).statusCode());
        String state="{\"activo\":false,\"version\":1,\"motivo\":\"Baja administrativa\"}";
        assertEquals(403,customer("PATCH","/api/clientes/"+customerId+"/estado",state,"seller.test","state-denied",true).statusCode());
        assertEquals(200,customer("PATCH","/api/clientes/"+customerId+"/estado",state,"admin.test","state-one",true).statusCode());
        assertFalse(json.readTree(get("/api/clientes/"+customerId,"seller.test",password).body()).get("activo").asBoolean());
        assertTrue(get("/api/clientes","seller.test",password).body().contains("Editado por otro vendedor"));
        assertEquals(originalCustomerReceipt,customer("POST","/api/clientes",base,"seller.test","create-one",true).body(),"Replay must return original snapshot after subsequent changes");
        String reactivate="{\"activo\":true,\"version\":2,\"motivo\":\"Reactivacion\"}";
        assertEquals(200,customer("PATCH","/api/clientes/"+customerId+"/estado",reactivate,"admin.test","state-two",true).statusCode());
        // Neither document nor name is a business key.
        for(int i=0;i<2;i++)
            assertEquals(201,customer("POST","/api/clientes","{\"nombre\":\"Duplicado permitido\",\"documento\":\"repetido\"}","admin.test","duplicate-"+i,true).statusCode());
        assertEquals(4,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE cliente_id="+customerId));
        assertEquals(4,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id WHERE h.cliente_id="+customerId+" AND o.actor_id IS NOT NULL"));
        assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE despues_json LIKE '%password%' OR despues_json LIKE '%$2%'"));
    }
    @Test @Order(9) void auditFailureRollsBackCustomerOperationAndKeyReservation() throws Exception {
        int customers=scalar("SELECT COUNT(*) FROM dbo.cliente"), operations=scalar("SELECT COUNT(*) FROM dbo.operacion"),
            entries=scalar("SELECT COUNT(*) FROM dbo.historial_cambio");
        try(var c=connection();var s=c.createStatement()) {
            s.execute("ALTER TABLE dbo.historial_cambio ADD CONSTRAINT ck_test_audit_failure CHECK (despues_json NOT LIKE '%FAIL_AUDIT%')");
        }
        try {
            assertEquals(409,customer("POST","/api/clientes","{\"nombre\":\"FAIL_AUDIT\"}","seller.test","rollback-key",true).statusCode());
            assertEquals(customers,scalar("SELECT COUNT(*) FROM dbo.cliente"));
            assertEquals(operations,scalar("SELECT COUNT(*) FROM dbo.operacion"));
            assertEquals(entries,scalar("SELECT COUNT(*) FROM dbo.historial_cambio"));
            String body="{\"nombre\":\"FAIL_AUDIT\",\"version\":3,\"motivo\":\"Fallo forzado\"}";
            assertEquals(409,customer("PUT","/api/clientes/"+customerId,body,"seller.test","rollback-edit",true).statusCode());
            assertEquals(3,json.readTree(get("/api/clientes/"+customerId,"seller.test",password).body()).get("version").asInt());
            assertEquals(operations,scalar("SELECT COUNT(*) FROM dbo.operacion"));
        } finally {
            try(var c=connection();var s=c.createStatement()) { s.execute("ALTER TABLE dbo.historial_cambio DROP CONSTRAINT ck_test_audit_failure"); }
        }
        assertEquals(201,customer("POST","/api/clientes","{\"nombre\":\"Recuperado\"}","seller.test","rollback-key",true).statusCode());
    }
    private HttpRequest ownCsrf(HttpClient http,HttpRequest original) throws Exception {
        var tokenRequest=HttpRequest.newBuilder(original.uri().resolve("/api/auth/csrf"))
            .header("Cookie",original.headers().firstValue("Cookie").orElseThrow()).GET().build();
        HttpResponse<String> response;
        try(var etapa=etapaPrueba("HTTP:CSRF:cliente-independiente")) {response=http.send(tokenRequest,HttpResponse.BodyHandlers.ofString());}
        assertEquals(200,response.statusCode());
        var token=json.readTree(response.body());
        String header=token.get("headerName").asText();
        return HttpRequest.newBuilder(original,(name,value)->!name.equalsIgnoreCase(header))
            .setHeader(header,token.get("token").asText()).build();
    }
    /** Cada contendiente conserva el par cookie/token de su solicitud autenticada. */
    private List<HttpResponse<String>> competing(HttpRequest one,HttpRequest two,String lockSql) throws Exception {
        try(var httpOne=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
            var httpTwo=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
            var lock=connection();var statement=lock.createStatement()) {
            one=ownCsrf(httpOne,one);
            two=ownCsrf(httpTwo,two);
            lock.setAutoCommit(false);
            statement.execute(lockSql);
            var first=httpOne.sendAsync(one,HttpResponse.BodyHandlers.ofString());
            var second=httpTwo.sendAsync(two,HttpResponse.BodyHandlers.ofString());
            boolean bothWaiting=false;
            String observed="";
            try {
                long deadline=System.nanoTime()+java.time.Duration.ofSeconds(20).toNanos();
                while(System.nanoTime()<deadline) {
                    try(var result=statement.executeQuery("SELECT COUNT(DISTINCT session_id) FROM sys.dm_os_waiting_tasks WHERE blocking_session_id>0 AND wait_type LIKE 'LCK%'")) {
                        result.next();
                        if(result.getInt(1)>=2) { bothWaiting=true; break; }
                    }
                    try(var result=statement.executeQuery("SELECT session_id,blocking_session_id,DB_NAME(database_id),status,wait_type FROM sys.dm_exec_requests WHERE session_id>50 AND session_id<>@@SPID")) {
                        var details=new StringBuilder();
                        while(result.next()) details.append("session=").append(result.getInt(1))
                            .append(",blocker=").append(result.getInt(2)).append(",db=").append(result.getString(3))
                            .append(",status=").append(result.getString(4)).append(",wait=").append(result.getString(5)).append("; ");
                        observed=details.toString();
                    }
                    if(first.isDone() && second.isDone()) break;
                    Thread.sleep(100);
                }
            } finally { lock.rollback(); }
            var responses=List.of(first.get(30,java.util.concurrent.TimeUnit.SECONDS),second.get(30,java.util.concurrent.TimeUnit.SECONDS));
            Files.writeString(Path.of("target/f2-concurrency-report.txt"),
                "twoDistinctSessionsBlocked="+bothWaiting+"; responses="+responses.stream().map(HttpResponse::statusCode).toList()+"; observed="+observed+"\n",
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            assertTrue(bothWaiting,"Two independent SQL sessions must overlap on real locks; observed="+observed+"; responses="+responses);
            return responses;
        }
    }    @Test @Order(10) void concurrentSameKeyAndDifferentContentUsePersistentUniqueness() throws Exception {
        String body="{\"nombre\":\"Concurrente identico\"}";
        var one=customerRequest("POST","/api/clientes",body,"seller.test","race-same",true);
        var two=customerRequest("POST","/api/clientes",body,"seller.test","race-same",true);
        var responses=competing(one,two,"SELECT id FROM dbo.operacion WITH (TABLOCKX,HOLDLOCK)");
        assertEquals(List.of(201,201),responses.stream().map(HttpResponse::statusCode).toList(),responses.toString());
        assertEquals(responses.get(0).body(),responses.get(1).body());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='race-same'"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.cliente WHERE nombre=N'Concurrente identico'"));
        one=customerRequest("POST","/api/clientes","{\"nombre\":\"Carrera A\"}","seller.test","race-different",true);
        two=customerRequest("POST","/api/clientes","{\"nombre\":\"Carrera B\"}","seller.test","race-different",true);
        responses=competing(one,two,"SELECT id FROM dbo.operacion WITH (TABLOCKX,HOLDLOCK)");
        assertEquals(List.of(201,409),responses.stream().map(HttpResponse::statusCode).sorted().toList(),responses.toString());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='race-different'"));
    }
    @Test @Order(11) void concurrentEditsSerializeAndRejectStaleVersion() throws Exception {
        String body="{\"nombre\":\"Actualizacion concurrente\",\"version\":3,\"motivo\":\"Correccion concurrente\"}";
        var one=customerRequest("PUT","/api/clientes/"+customerId,body,"seller.test","edit-race-a",true);
        var two=customerRequest("PUT","/api/clientes/"+customerId,body,"admin.test","edit-race-b",true);
        var responses=competing(one,two,"SELECT id FROM dbo.cliente WITH (UPDLOCK,HOLDLOCK) WHERE id="+customerId);
        assertEquals(List.of(200,409),responses.stream().map(HttpResponse::statusCode).sorted().toList(),responses.toString());
        assertEquals(4,json.readTree(get("/api/clientes/"+customerId,"seller.test",password).body()).get("version").asInt());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia IN ('edit-race-a','edit-race-b')"));
    }
    @Test @Order(12) void migrationConstraintsAndExactKeysAreEnforcedBySqlServer() throws Exception {
        try(var c=connection();var s=c.createStatement()) {
            assertThrows(SQLException.class,()->s.execute("INSERT dbo.cliente(nombre,activo,version,creado_en) VALUES(N' ',1,0,SYSUTCDATETIME())"));
            assertThrows(SQLException.class,()->s.execute("INSERT dbo.historial_cambio(operacion_id,antes_json) SELECT TOP 1 id,N'{}' FROM dbo.operacion"));
            assertThrows(SQLException.class,()->s.execute("INSERT dbo.historial_cambio(operacion_id,cliente_id,despues_json) SELECT TOP 1 id,"+customerId+",N'invalid' FROM dbo.operacion"));
        }
        String body="{\"nombre\":\"Ambito de clave\"}";
        assertEquals(201,customer("POST","/api/clientes",body,"seller.test","Case-Key",true).statusCode());
        assertEquals(201,customer("POST","/api/clientes",body,"seller.test","case-key",true).statusCode());
        assertEquals(201,customer("POST","/api/clientes",body,"admin.test","case-key",true).statusCode());
        assertEquals(400,customer("POST","/api/clientes",body,"seller.test","has space",true).statusCode());
    }
    @Test @Order(13) void editAndStateReplayRemainOriginalAndDoNotChangeCurrentVersion() throws Exception {
        String edit="{\"nombre\":\"Editado por otro vendedor\",\"documento\":\"repetido\",\"version\":0,\"motivo\":\"Correccion\"}";
        var replay=customer("PUT","/api/clientes/"+customerId,edit,"new.seller","edit-one",true);
        assertEquals(200,replay.statusCode());
        assertEquals(1,json.readTree(replay.body()).get("cliente").get("version").asInt());
        assertEquals(409,customer("PUT","/api/clientes/"+customerId,edit.replace("Correccion","Otro motivo"),"new.seller","edit-one",true).statusCode());
        String state="{\"activo\":false,\"version\":1,\"motivo\":\"Baja administrativa\"}";
        replay=customer("PATCH","/api/clientes/"+customerId+"/estado",state,"admin.test","state-one",true);
        assertEquals(200,replay.statusCode());
        assertFalse(json.readTree(replay.body()).get("cliente").get("activo").asBoolean());
        assertEquals(409,customer("PATCH","/api/clientes/"+customerId+"/estado",state.replace("false","true"),"admin.test","state-one",true).statusCode());
        var current=json.readTree(get("/api/clientes/"+customerId,"seller.test",password).body());
        assertTrue(current.get("activo").asBoolean()); assertEquals(4,current.get("version").asInt());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id JOIN dbo.usuario u ON u.id=o.actor_id WHERE h.cliente_id="+customerId+" AND o.tipo='CREAR_CLIENTE' AND u.username='seller.test' AND h.antes_json IS NULL"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id JOIN dbo.usuario u ON u.id=o.actor_id WHERE h.cliente_id="+customerId+" AND o.clave_idempotencia='edit-one' AND u.username='new.seller' AND o.motivo=N'Correccion' AND JSON_VALUE(h.antes_json,'$.nombre')=N'Niño Álvarez' AND JSON_VALUE(h.despues_json,'$.nombre')=N'Editado por otro vendedor'"));
    }

    private int crearClienteBusqueda(String nombre, String documento, String key) throws Exception {
        var body = new HashMap<String, Object>();
        body.put("nombre", nombre);
        if (documento != null) body.put("documento", documento);
        var response = customer("POST", "/api/clientes", json.writeValueAsString(body), "seller.test", key, true);
        assertEquals(201, response.statusCode(), response.body());
        return json.readTree(response.body()).get("cliente").get("id").asInt();
    }

    private String rutaBusqueda(String nombre, String dni) {
        var parameters = new ArrayList<String>();
        if (nombre != null) parameters.add("nombre=" + URLEncoder.encode(nombre, StandardCharsets.UTF_8));
        if (dni != null) parameters.add("dni=" + URLEncoder.encode(dni, StandardCharsets.UTF_8));
        return "/api/clientes" + (parameters.isEmpty() ? "" : "?" + String.join("&", parameters));
    }

    private List<Integer> idsClientes(String path, String username) throws Exception {
        var response = get(path, username, password);
        assertEquals(200, response.statusCode(), response.body());
        var body = json.readTree(response.body());
        assertTrue(body.isArray(), response.body());
        var ids = new ArrayList<Integer>();
        for (var item : body) ids.add(item.get("id").asInt());
        return ids;
    }

    @Test @Order(14)
    void busquedasNombreDocumentoAndIncluyenInactivosYRespetanPermisos() throws Exception {
        int maria = crearClienteBusqueda("C4 MARIA", "00012345", "c4-maria");
        int marco = crearClienteBusqueda("C4 MARCO", "0012345", "c4-marco");
        int marta = crearClienteBusqueda("C4 MARTA", "00012345", "c4-marta");
        int lucia = crearClienteBusqueda("C4 Lucía", "00012345", "c4-lucia");
        var state = customer("PATCH", "/api/clientes/" + marta + "/estado",
                "{\"activo\":false,\"version\":0,\"motivo\":\"Prueba de búsqueda de inactivos\"}",
                "admin.test", "c4-marta-inactiva", true);
        assertEquals(200, state.statusCode(), state.body());

        var names = List.of(maria, marco, marta);
        assertEquals(names, idsClientes(rutaBusqueda("MAR", null), "seller.test"));
        assertEquals(names, idsClientes(rutaBusqueda("mar", null), "admin.test"));
        assertEquals(names, idsClientes(rutaBusqueda("mAr", null), "seller.test"));
        assertEquals(List.of(maria, marta, lucia), idsClientes(rutaBusqueda(null, "00012345"), "seller.test"));
        assertEquals(List.of(maria, marta, lucia), idsClientes(rutaBusqueda(null, "00012345"), "admin.test"));
        assertEquals(List.of(marco), idsClientes(rutaBusqueda(null, "0012345"), "seller.test"));
        assertTrue(idsClientes(rutaBusqueda(null, "12345"), "seller.test").isEmpty());
        assertTrue(idsClientes(rutaBusqueda(null, "000123"), "admin.test").isEmpty());
        assertEquals(List.of(maria, marta), idsClientes(rutaBusqueda("mar", "00012345"), "seller.test"));
        assertEquals(List.of(marco), idsClientes(rutaBusqueda("mar", "0012345"), "admin.test"));
        assertTrue(idsClientes(rutaBusqueda("Lucía", "0012345"), "seller.test").isEmpty());
        assertFalse(json.readTree(get(rutaBusqueda("MARTA", "00012345"), "seller.test", password).body())
                .get(0).get("activo").asBoolean());
        assertEquals(401, get(rutaBusqueda("MAR", "00012345"), null, null).statusCode());
    }

    @Test @Order(15)
    void busquedasPaginadasYListadoSinFiltrosConservanElContrato() throws Exception {
        int first = crearClienteBusqueda("C4 PAGE C", "C4-PAGE", "c4-page-c");
        int second = crearClienteBusqueda("C4 PAGE A", "C4-PAGE", "c4-page-a");
        int third = crearClienteBusqueda("C4 PAGE B", "C4-PAGE", "c4-page-b");
        String path = rutaBusqueda("C4 PAGE", null);
        assertEquals(List.of(first, second, third), idsClientes(path, "seller.test"));
        assertEquals(List.of(first), idsClientes(path + "&page=0&size=1", "seller.test"));
        assertEquals(List.of(second), idsClientes(path + "&page=1&size=1", "admin.test"));
        assertEquals(List.of(third), idsClientes(path + "&page=2&size=1", "seller.test"));
        assertTrue(idsClientes(path + "&page=3&size=1", "seller.test").isEmpty());
        assertEquals(List.of(first, second, third), idsClientes(path + "&size=100", "admin.test"));
        assertEquals(idsClientes(path, "seller.test"), idsClientes(path, "seller.test"));
        assertEquals(List.of(first, second, third),
                idsClientes(rutaBusqueda("  C4 PAGE\u2003", " C4-PAGE "), "seller.test"));
        assertEquals(List.of(first, second, third), idsClientes(rutaBusqueda(" ", "C4-PAGE"), "admin.test"));
        for (String invalid : List.of("&page=-1", "&size=0", "&size=101"))
            assertEquals(400, get(path + invalid, "seller.test", password).statusCode());

        var withoutFilters = get("/api/clientes?page=0&size=100", "seller.test", password);
        assertEquals(200, withoutFilters.statusCode());
        assertEquals(withoutFilters.body(), get(rutaBusqueda("", "") + "&page=0&size=100", "seller.test", password).body());
        assertEquals(withoutFilters.body(), get(rutaBusqueda(" \u2003", " ") + "&page=0&size=100", "admin.test", password).body());
        assertEquals(get("/api/clientes", "seller.test", password).body(),
                get("/api/clientes?page=0&size=50", "seller.test", password).body());
        var expected = new ArrayList<Integer>();
        try (var connection = connection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT TOP(100) id FROM dbo.cliente ORDER BY id")) {
            while (rows.next()) expected.add(rows.getInt(1));
        }
        assertEquals(expected, idsClientes("/api/clientes?page=0&size=100", "seller.test"));
    }

    @Test @Order(16)
    void busquedasTratanTextoEspecialYDocumentosComoLiterales() throws Exception {
        int literal = crearClienteBusqueda("C4 Oferta 50%_[", "00ABC-7", "c4-literal");
        crearClienteBusqueda("C4 Oferta 500X", null, "c4-sin-comodines");
        int apostrophe = crearClienteBusqueda("C4 O'Connor", "C4' OR 1=1--", "c4-apostrofe");
        assertEquals(List.of(literal), idsClientes(rutaBusqueda("50%_[", null), "seller.test"));
        assertEquals(List.of(literal), idsClientes(rutaBusqueda(null, "00ABC-7"), "admin.test"));
        assertEquals(List.of(apostrophe), idsClientes(rutaBusqueda("O'Connor", null), "seller.test"));
        assertEquals(List.of(apostrophe), idsClientes(rutaBusqueda(null, "C4' OR 1=1--"), "admin.test"));
        assertTrue(idsClientes(rutaBusqueda(null, "x' OR 1=1--"), "seller.test").isEmpty());
    }

    @AfterAll void stop() {
        long cierreInicio=System.nanoTime();
        try {
            try { guardaEsperas.close(); }
            finally { if (context != null) context.close(); }
        }
        finally {
            if (capability != null) ContainerOnlyDriver.revoke(capability);
            try { if (sql != null) sql.close(); }
            finally { if(diagnosticoGetF6 || cierreFuncionalF6) getF6Evento("RECURSOS_CERRADOS duracionNs="+(System.nanoTime()-cierreInicio)
                    +" contextoActivo="+(context!=null && context.isActive())+" guardaCerrada="+guardaEsperas.recursosCerrados()); }
        }
    }
    private int guiaCobro(int cliente,String numero) throws Exception {
        var response=customer("POST","/api/guias","{\"clienteId\":"+cliente+",\"numeroGuia\":\""+numero+"\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":100}","seller.test","alta-"+numero,true);
        assertEquals(201,response.statusCode(),response.body());return json.readTree(response.body()).get("guia").get("id").asInt();
    }
    private String cobro(int cliente,int guia,String monto) {
        return "{\"clienteId\":"+cliente+",\"guiaId\":"+guia+",\"monto\":"+monto+",\"metodoPago\":\"YAPE\",\"fechaPago\":\"2026-01-02\",\"referencia\":\"Ref\"}";
    }
    private void ejecutarSql(String sql) throws Exception {try(var c=connection();var st=c.createStatement()){st.execute(sql);}}
    @Test @Order(48) void deudoresContratoYCalculos() throws Exception {
        prepararBaseVacia();habilitarSnapshotEfimero();
        String ruta="/api/clientes/deudores";
        assertEquals(401,get(ruta,null,null).statusCode());assertEquals(401,get(ruta,"inactive.test",password).statusCode());
        for(String q:List.of("?page=-1","?size=0","?size=101","?page=x"))assertEquals(400,get(ruta+q,"seller.test",password).statusCode());
        assertEquals(0,json.readTree(get(ruta,"seller.test",password).body()).get("content").size());
        int c=crearClienteBusqueda("Deudor A",null,"deudor-a"),d=crearClienteBusqueda("Deudor B",null,"deudor-b"),e=crearClienteBusqueda("Sin guias",null,"deudor-c"),f=crearClienteBusqueda("Liquidado",null,"deudor-d");
        int a=guiaCobro(c,"890001"),b=guiaCobro(c,"890002"),g=guiaCobro(d,"890003"),h=guiaCobro(f,"890004");
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+d);
        assertEquals(201,customer("POST","/api/cobranzas",cobro(f,h,"100"),"seller.test","deudor-liquidar",true).statusCode());
        var p=json.readTree(get(ruta+"?size=1","seller.test",password).body());assertTrue(p.get("hasNext").asBoolean());assertEquals(c,p.get("content").get(0).get("clienteId").asInt());assertEquals(200,p.get("content").get(0).get("deudaPendienteTotal").asInt());assertEquals(2,p.get("content").get(0).get("cantidadGuiasPendientes").asInt());
        p=json.readTree(get(ruta+"?page=1&size=1","admin.test",password).body());assertEquals(d,p.get("content").get(0).get("clienteId").asInt());assertFalse(p.get("content").get(0).get("activo").asBoolean());assertFalse(p.get("hasNext").asBoolean());
        assertEquals(201,customer("POST","/api/cobranzas",cobro(c,a,"20"),"seller.test","deudor-directo",true).statusCode());
        var fifo=customer("POST","/api/cobranzas",fifo(c,"100"),"seller.test","deudor-fifo",true);assertEquals(201,fifo.statusCode());
        assertEquals(201,customer("POST","/api/cobranzas",manual(d,"10","["+destino(g,"10")+"]"),"seller.test","deudor-manual",true).statusCode());
        p=json.readTree(get(ruta,"seller.test",password).body());assertEquals(d,p.get("content").get(0).get("clienteId").asInt());assertEquals(90,p.get("content").get(0).get("deudaPendienteTotal").asInt());assertEquals(80,p.get("content").get(1).get("deudaPendienteTotal").asInt());
        int pago=json.readTree(fifo.body()).get("pagoId").asInt();assertEquals(201,customer("POST",rutaReversion(pago),MOTIVO_REV,"admin.test","deudor-rev",true).statusCode());
        p=json.readTree(get(ruta,"seller.test",password).body());assertEquals(180,p.get("content").get(0).get("deudaPendienteTotal").asInt());
        // Fixture: el alta exige cliente activo; el listado debe seguir incluyendo al inactivo.
        ejecutarSql("UPDATE dbo.cliente SET activo=1 WHERE id="+d);
        int k=guiaCobro(d,"890005");ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+d);
        assertEquals(200,customer("PATCH","/api/guias/"+k+"/importe",importeRequest(0,"90"),"seller.test","deudor-corr",true).statusCode());
        p=json.readTree(get(ruta,"seller.test",password).body());assertEquals(c,p.get("content").get(0).get("clienteId").asInt());assertEquals(d,p.get("content").get(1).get("clienteId").asInt());assertEquals(180,p.get("content").get(1).get("deudaPendienteTotal").asInt());
        assertEquals(0,json.readTree(get(ruta+"?page=2147483647&size=100","seller.test",password).body()).get("content").size());
        var stats=context.getBean(EntityManagerFactory.class).unwrap(org.hibernate.SessionFactory.class).getStatistics();stats.setStatisticsEnabled(true);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {for(int size:List.of(1,100)){stats.clear();context.getBean(com.lionsun.clientes.service.DeudoresConsultaService.class).listar(0,size);assertEquals(1,stats.getQueryExecutionCount());}}
        finally {stats.setStatisticsEnabled(false);org.springframework.security.core.context.SecurityContextHolder.clearContext();}
    }
    @Test @Order(49) void deudoresIntegridadFueraDePagina() throws Exception {
        int c=crearClienteBusqueda("Integridad deudores",null,"deudor-integridad");int g=guiaCobro(c,"890010");
        String ruta="/api/clientes/deudores?page=2147483647&size=100";
        ejecutarSql("UPDATE dbo.ajuste SET tipo='CORRECCION_CARGO' WHERE venta_id="+g);
        try {assertEquals(500,get(ruta,"seller.test",password).statusCode());assertEquals(500,get("/api/clientes/deudores?size=1","seller.test",password).statusCode());}
        finally {ejecutarSql("UPDATE dbo.ajuste SET tipo='INICIAL' WHERE venta_id="+g);}
        var p=customer("POST","/api/cobranzas",cobro(c,g,"10"),"seller.test","deudor-int-pay",true);assertEquals(201,p.statusCode());var pago=json.readTree(p.body());
        int app=scalar("SELECT id FROM dbo.aplicacion_pago WHERE pago_id="+pago.get("pagoId").asInt());int op=pago.get("operacionId").asInt();
        ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES("+app+","+op+",11,'2026-11-15')");
        try {assertEquals(500,get(ruta,"seller.test",password).statusCode());}
        finally {ejecutarSql("DELETE dbo.compensacion_aplicacion WHERE aplicacion_id="+app);}
        ejecutarSql("UPDATE dbo.ajuste SET monto=1 WHERE venta_id="+g);
        try {assertEquals(500,get(ruta,"seller.test",password).statusCode());}
        finally {ejecutarSql("UPDATE dbo.ajuste SET monto=100 WHERE venta_id="+g);}
        assertEquals(200,get(ruta,"seller.test",password).statusCode());
    }
    @Test @Order(50) void deudoresConcurrenciaYAislamiento() throws Exception {
        // El servicio ahora establece su propia transacción: rechazar una exterior conserva su aislamiento.
        var tx=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
        tx.setReadOnly(true);tx.setIsolationLevel(Connection.TRANSACTION_SERIALIZABLE);
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(context.getBean(javax.sql.DataSource.class));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {tx.execute(status->{
            assertThrows(IllegalStateException.class,()->context.getBean(com.lionsun.clientes.service.DeudoresConsultaService.class).listar(0,20));
            assertEquals(4,jdbc.queryForObject("SELECT transaction_isolation_level FROM sys.dm_exec_sessions WHERE session_id=@@SPID",Integer.class));
            return null;
        });} finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        verificarPoolEvaluacion();
    }
    @Test @Order(51) void deudoresEscritorAntesDeLectura() throws Exception {
        int c=crearClienteBusqueda("Escritor primero",null,"deudor-writer");int g=guiaCobro(c,"890030");
        var adquirido=new java.util.concurrent.CountDownLatch(1);var liberar=new java.util.concurrent.CountDownLatch(1);
        var primera=new java.util.concurrent.atomic.AtomicBoolean(true);var spid=new java.util.concurrent.atomic.AtomicInteger();
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(context.getBean(javax.sql.DataSource.class));
        var proxy=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.clientes.repository.ClienteRepository.class);
        org.aopalliance.intercept.MethodInterceptor pausa=inv->{
            var valor=inv.proceed();
            if(inv.getMethod().getName().equals("bloquearCuentaCobro") && inv.getArguments()[0].equals(c) && primera.compareAndSet(true,false)) {
                spid.set(jdbc.queryForObject("SELECT @@SPID",Integer.class));adquirido.countDown();
                if(!liberar.await(15,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("Prueba no libero escritor");
            }
            return valor;
        };
        var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor(pausa);proxy.addAdvisor(0,advisor);
        java.util.concurrent.CompletableFuture<HttpResponse<String>> escritor=null,lector=null;
        try {
            escritor=client.sendAsync(customerRequest("POST","/api/cobranzas",cobro(c,g,"10"),"seller.test","deudor-writer-pay",true),HttpResponse.BodyHandlers.ofString());
            assertTrue(adquirido.await(10,java.util.concurrent.TimeUnit.SECONDS));
            lector=client.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/clientes/deudores")).header("Cookie",cookieSesion("seller.test",password)).GET().build(),HttpResponse.BodyHandlers.ofString());
            // SNAPSHOT debe completar sin esperar la puerta X del cliente: ve el estado confirmado anterior.
            var previa=lector.get(10,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,previa.statusCode(),previa.body());assertEquals(100,deudaHttp(previa.body(),c));
            liberar.countDown();
            var w=escritor.get(30,java.util.concurrent.TimeUnit.SECONDS);var r=lector.get(30,java.util.concurrent.TimeUnit.SECONDS);
            // Diagnóstico efímero: conservar system_health antes de destruir el contenedor.
            try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT CAST(t.target_data AS xml).query('/RingBufferTarget/event[@name=\"xml_deadlock_report\"]') FROM sys.dm_xe_session_targets t JOIN sys.dm_xe_sessions s ON s.address=t.event_session_address WHERE s.name='system_health' AND t.target_name='ring_buffer'")) {
              if(rs.next())Files.writeString(Path.of("target/deudores-deadlocks.xml"),rs.getString(1));
            }
            try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT p.hobt_id,OBJECT_NAME(p.object_id),i.name FROM sys.partitions p JOIN sys.indexes i ON i.object_id=p.object_id AND i.index_id=p.index_id")) {
              var datos=new StringBuilder();while(rs.next())datos.append(rs.getLong(1)).append(" ").append(rs.getString(2)).append(" ").append(rs.getString(3)).append("\n");Files.writeString(Path.of("target/deudores-hobts.txt"),datos);
            }
            assertEquals(201,w.statusCode(),w.body());assertEquals(200,r.statusCode(),r.body());
        } finally {liberar.countDown();proxy.removeAdvisor(advisor);}
    }
    // Evaluación exclusivamente efímera. No cambia el servicio/endpoint SERIALIZABLE.
    private <T> T evaluarSnapshot(java.util.function.Function<org.springframework.transaction.TransactionStatus,T> lectura) {
        assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
        var manager=context.getBean(org.springframework.transaction.PlatformTransactionManager.class);
        var definition=new org.springframework.transaction.TransactionDefinition() {
            @Override public int getIsolationLevel(){return 4096;} // SQLServerConnection.TRANSACTION_SNAPSHOT
            @Override public boolean isReadOnly(){return true;}
            @Override public String getName(){return "evaluacion-deudores-snapshot";}
        };
        var status=manager.getTransaction(definition);
        try {var resultado=lectura.apply(status);manager.commit(status);return resultado;}
        catch(RuntimeException|Error e){if(!status.isCompleted())manager.rollback(status);throw e;}
    }
    private java.util.List<com.lionsun.clientes.dto.ClienteDeudorResponse> filasSnapshot(long offset,int limite) {
        var filas=context.getBean(com.lionsun.clientes.repository.ClienteRepository.class).deudores(offset,limite);
        assertFalse(filas.isEmpty());var salida=new ArrayList<com.lionsun.clientes.dto.ClienteDeudorResponse>();
        for(var f:filas){
            if(f.getInvalido()!=0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR);
            if(f.getClienteId()!=null){assertTrue(f.getDeuda().signum()>0);assertTrue(f.getPendientes()>0);
              salida.add(new com.lionsun.clientes.dto.ClienteDeudorResponse(f.getClienteId(),f.getNombre(),f.getActivo(),f.getDeuda().setScale(2,java.math.RoundingMode.UNNECESSARY),f.getPendientes()));}
        }return List.copyOf(salida);
    }
    private void verificarPoolEvaluacion() throws Exception {
        var ds=context.getBean(javax.sql.DataSource.class);
        try(var a=ds.getConnection();var b=ds.getConnection();var c=ds.getConnection()){
          for(var conn:List.of(a,b,c))try(var st=conn.createStatement();var rs=st.executeQuery("SELECT transaction_isolation_level FROM sys.dm_exec_sessions WHERE session_id=@@SPID")){
            assertTrue(rs.next());assertEquals(2,rs.getInt(1));assertEquals(Connection.TRANSACTION_READ_COMMITTED,conn.getTransactionIsolation());
          }
        }
    }
    private void habilitarSnapshotEfimero() throws Exception {
        assertTrue(sql.isRunning());assertTrue(database.matches("lionsun_f1_[0-9a-f]{32}"));
        try(var conn=connection();var st=conn.createStatement()){
          try(var rs=st.executeQuery("SELECT DB_NAME(),snapshot_isolation_state,is_read_committed_snapshot_on FROM sys.databases WHERE name=DB_NAME()")){
            assertTrue(rs.next());assertEquals(database,rs.getString(1));assertEquals(0,rs.getInt(2));assertEquals(0,rs.getInt(3));
          }
          assertTrue(conn.getAutoCommit());assertEquals(database,conn.getCatalog());
          st.execute("ALTER DATABASE ["+database+"] SET ALLOW_SNAPSHOT_ISOLATION ON");
          try(var rs=st.executeQuery("SELECT snapshot_isolation_state,is_read_committed_snapshot_on FROM sys.databases WHERE name=DB_NAME()")){
            assertTrue(rs.next());assertEquals(1,rs.getInt(1));assertEquals(0,rs.getInt(2));
          }
        }
    }
    @Test @Order(52) void snapshotHabilitacionYContrato() throws Exception {
        prepararBaseVacia();
        habilitarSnapshotEfimero();
        assertTrue(evaluarSnapshot(s->filasSnapshot(0,21)).isEmpty());
        int a=crearClienteBusqueda("Snapshot A",null,"snap-a"),b=crearClienteBusqueda("Snapshot B",null,"snap-b");
        guiaCobro(a,"891001");guiaCobro(b,"891002");ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+b);
        var filas=evaluarSnapshot(s->filasSnapshot(0,2));assertEquals(List.of(a,b),filas.stream().map(com.lionsun.clientes.dto.ClienteDeudorResponse::clienteId).toList());
        assertFalse(filas.get(1).activo());assertEquals(new java.math.BigDecimal("100.00"),filas.getFirst().deudaPendienteTotal());
        assertEquals(b,evaluarSnapshot(s->filasSnapshot(1,1)).getFirst().clienteId());assertTrue(evaluarSnapshot(s->filasSnapshot(2000,2)).isEmpty());
        verificarPoolEvaluacion();
    }
    @Test @Order(53) void snapshotLecturaAntesDeEscritores() throws Exception {
        int c=crearClienteBusqueda("Snapshot carreras",null,"snap-race");int a=guiaCobro(c,"891010"),b=guiaCobro(c,"891011");
        var original=customer("POST","/api/cobranzas",cobro(c,a,"10"),"seller.test","snap-orig",true);assertEquals(201,original.statusCode());
        var requests=List.of(customerRequest("POST","/api/cobranzas",fifo(c,"20"),"seller.test","snap-fifo",true),
          customerRequest("PATCH","/api/guias/"+b+"/importe",importeRequest(0,"130"),"seller.test","snap-corr",true),
          customerRequest("POST",rutaReversion(json.readTree(original.body()).get("pagoId").asInt()),MOTIVO_REV,"admin.test","snap-rev",true));
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(context.getBean(javax.sql.DataSource.class));
        int[] esperado={170,200,210};
        for(int i=0;i<requests.size();i++){
          var request=ownCsrf(client,requests.get(i));
          evaluarSnapshot(status->{
            assertEquals(5,jdbc.queryForObject("SELECT transaction_isolation_level FROM sys.dm_exec_sessions WHERE session_id=@@SPID",Integer.class));
            assertEquals(4096,org.springframework.transaction.support.TransactionSynchronizationManager.getCurrentTransactionIsolationLevel());
            var antes=filasSnapshot(0,100);
            try{var writer=client.sendAsync(request,HttpResponse.BodyHandlers.ofString()).get(20,java.util.concurrent.TimeUnit.SECONDS);assertTrue(List.of(200,201).contains(writer.statusCode()),writer.body());}
            catch(Exception e){throw new RuntimeException(e);}
            assertEquals(antes,filasSnapshot(0,100));return null;
          });
          var actual=evaluarSnapshot(s->filasSnapshot(0,100)).stream().filter(f->f.clienteId()==c).findFirst().orElseThrow();
          assertEquals(esperado[i],actual.deudaPendienteTotal().intValueExact());verificarPoolEvaluacion();
        }
    }
    @Test @Order(54) void snapshotEscritorAntesDeLectura() throws Exception {
        int c=crearClienteBusqueda("Snapshot escritor",null,"snap-writer");int g=guiaCobro(c,"891020");
        var adquirido=new java.util.concurrent.CountDownLatch(1);var liberar=new java.util.concurrent.CountDownLatch(1);var una=new java.util.concurrent.atomic.AtomicBoolean(true);
        var proxy=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.clientes.repository.ClienteRepository.class);
        org.aopalliance.intercept.MethodInterceptor pausa=inv->{var valor=inv.proceed();
          if(inv.getMethod().getName().equals("bloquearCuentaCobro") && inv.getArguments()[0].equals(c) && una.compareAndSet(true,false)){
            adquirido.countDown();if(!liberar.await(15,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("Escritor no liberado");
          }return valor;};
        var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor(pausa);proxy.addAdvisor(0,advisor);
        try {
          var writer=client.sendAsync(customerRequest("POST","/api/cobranzas",cobro(c,g,"10"),"seller.test","snap-writer-pay",true),HttpResponse.BodyHandlers.ofString());
          assertTrue(adquirido.await(10,java.util.concurrent.TimeUnit.SECONDS));
          evaluarSnapshot(status->{var antes=filasSnapshot(0,100);liberar.countDown();
            try{assertEquals(201,writer.get(20,java.util.concurrent.TimeUnit.SECONDS).statusCode());}catch(Exception e){throw new RuntimeException(e);}
            assertEquals(antes,filasSnapshot(0,100));return null;});
          assertEquals(90,evaluarSnapshot(s->filasSnapshot(0,100)).stream().filter(f->f.clienteId()==c).findFirst().orElseThrow().deudaPendienteTotal().intValueExact());
        }finally{liberar.countDown();proxy.removeAdvisor(advisor);}
        verificarPoolEvaluacion();
    }
    @Test @Order(55) void snapshotIntegridadYRestauracionTrasError() throws Exception {
        int c=crearClienteBusqueda("Snapshot integridad",null,"snap-integridad");int g=guiaCobro(c,"891030");
        evaluarSnapshot(status->{filasSnapshot(0,100);status.setRollbackOnly();return null;});verificarPoolEvaluacion();
        assertThrows(IllegalStateException.class,()->evaluarSnapshot(status->{filasSnapshot(0,100);throw new IllegalStateException("Fallo de evaluacion");}));verificarPoolEvaluacion();
        ejecutarSql("UPDATE dbo.ajuste SET tipo='CORRECCION_CARGO' WHERE venta_id="+g);
        try{assertThrows(org.springframework.web.server.ResponseStatusException.class,()->evaluarSnapshot(s->filasSnapshot(214748364700L,101)));verificarPoolEvaluacion();}
        finally{ejecutarSql("UPDATE dbo.ajuste SET tipo='INICIAL' WHERE venta_id="+g);}
        var p=customer("POST","/api/cobranzas",manual(c,"10","["+destino(g,"10")+"]"),"seller.test","snap-int-pay",true);assertEquals(201,p.statusCode());
        int app=scalar("SELECT id FROM dbo.aplicacion_pago WHERE pago_id="+json.readTree(p.body()).get("pagoId").asInt());int op=json.readTree(p.body()).get("operacionId").asInt();
        ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES("+app+","+op+",11,'2026-11-15')");
        try{assertThrows(org.springframework.web.server.ResponseStatusException.class,()->evaluarSnapshot(s->filasSnapshot(214748364700L,101)));verificarPoolEvaluacion();}
        finally{ejecutarSql("DELETE dbo.compensacion_aplicacion WHERE aplicacion_id="+app);}
        assertEquals(90,evaluarSnapshot(s->filasSnapshot(0,100)).stream().filter(f->f.clienteId()==c).findFirst().orElseThrow().deudaPendienteTotal().intValueExact());
        verificarPoolEvaluacion();
    }
    @Test @Order(47) void deudoresSnapshotObligatorio() throws Exception {
        var response=get("/api/clientes/deudores","seller.test",password);
        assertEquals(503,response.statusCode(),response.body());
        assertFalse(response.body().contains("Idempotency"));assertFalse(response.body().contains("3951"));
        verificarPoolEvaluacion();habilitarSnapshotEfimero();
        assertEquals(200,get("/api/clientes/deudores","seller.test",password).statusCode());verificarPoolEvaluacion();
    }
    @Test @Order(56) void deudoresSnapshotHttpConcurrente() throws Exception {
        // Permitir ejecución aislada con el mismo aprovisionamiento efímero verificado.
        if(scalar("SELECT snapshot_isolation_state FROM sys.databases WHERE name=DB_NAME()") == 0)habilitarSnapshotEfimero();
        int c=crearClienteBusqueda("Deudores HTTP snapshot",null,"snap-http");int a=guiaCobro(c,"892001"),b=guiaCobro(c,"892002");
        var p=customer("POST","/api/cobranzas",cobro(c,a,"10"),"seller.test","snap-http-orig",true);assertEquals(201,p.statusCode());
        var requests=List.of(customerRequest("POST","/api/cobranzas",fifo(c,"20"),"seller.test","snap-http-pay",true),
          customerRequest("PATCH","/api/guias/"+b+"/importe",importeRequest(0,"130"),"seller.test","snap-http-corr",true),
          customerRequest("POST",rutaReversion(json.readTree(p.body()).get("pagoId").asInt()),MOTIVO_REV,"admin.test","snap-http-rev",true));
        int[] previos={190,170,200},posteriores={170,200,210};
        var proxy=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.clientes.repository.ClienteRepository.class);
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(context.getBean(javax.sql.DataSource.class));
        for(int i=0;i<requests.size();i++){
          var request=ownCsrf(client,requests.get(i));var leido=new java.util.concurrent.CountDownLatch(1);var liberar=new java.util.concurrent.CountDownLatch(1);var una=new java.util.concurrent.atomic.AtomicBoolean(true);
          var etapa=new java.util.concurrent.atomic.AtomicReference<String>("http-pendiente");
          org.aopalliance.intercept.MethodInterceptor pausa=inv->{
            if(inv.getMethod().getName().equals("deudores"))etapa.set("consulta-iniciada");
            var resultado=inv.proceed();
            if(inv.getMethod().getName().equals("deudores") && una.compareAndSet(true,false)){
              etapa.set("consulta-ejecutada; verificando-aislamiento");
              assertEquals(5,jdbc.queryForObject("SELECT transaction_isolation_level FROM sys.dm_exec_sessions WHERE session_id=@@SPID",Integer.class));
              etapa.set("aislamiento-verificado");
              leido.countDown();if(!liberar.await(15,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("Lectura no liberada");
            }return resultado;};
          var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor(pausa);proxy.addAdvisor(0,advisor);
          try{
            var read=client.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/clientes/deudores?size=100")).header("Cookie",cookieSesion("seller.test",password)).GET().build(),HttpResponse.BodyHandlers.ofString());
            boolean listo=leido.await(10,java.util.concurrent.TimeUnit.SECONDS);
            if(!listo)Files.writeString(Path.of("target/deudores-senal.txt"),"iteracion="+i+"; etapa="+etapa.get()+"; httpDone="+read.isDone()+"; respuesta="+(read.isDone()?read.join().statusCode()+" "+read.join().body():"pendiente"));
            assertTrue(listo,"Consulta sin señal: iteracion="+i+", etapa="+etapa.get()+", HTTP terminado="+read.isDone());
            var write=client.sendAsync(request,HttpResponse.BodyHandlers.ofString()).get(20,java.util.concurrent.TimeUnit.SECONDS);assertTrue(List.of(200,201).contains(write.statusCode()),write.body());
            liberar.countDown();var response=read.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,response.statusCode(),response.body());
            assertEquals(previos[i],deudaHttp(response.body(),c));
          }finally{liberar.countDown();proxy.removeAdvisor(advisor);}
          var actual=get("/api/clientes/deudores?size=100","seller.test",password);assertEquals(200,actual.statusCode());assertEquals(posteriores[i],deudaHttp(actual.body(),c));verificarPoolEvaluacion();
        }
        // Excepción de lectura inducida tras ejecutar la consulta: rollback y restauración del pool.
        var una=new java.util.concurrent.atomic.AtomicBoolean(true);
        var fallo=new org.springframework.aop.support.DefaultPointcutAdvisor((org.aopalliance.intercept.MethodInterceptor)inv->{var valor=inv.proceed();if(inv.getMethod().getName().equals("deudores") && una.compareAndSet(true,false))throw new org.springframework.dao.QueryTimeoutException("Fallo inducido");return valor;});
        proxy.addAdvisor(0,fallo);
        try{assertEquals(503,get("/api/clientes/deudores","seller.test",password).statusCode());}finally{proxy.removeAdvisor(fallo);}
        verificarPoolEvaluacion();assertEquals(200,get("/api/clientes/deudores","seller.test",password).statusCode());
    }
    private int deudaHttp(String body,int cliente) throws Exception {
        for(var f:json.readTree(body).get("content"))if(f.get("clienteId").asInt()==cliente)return f.get("deudaPendienteTotal").asInt();
        throw new AssertionError("Cliente no incluido");
    }
    private String rutaReversion(int pago) {return "/api/admin/pagos/"+pago+"/reversion";}
    private static final String MOTIVO_REV="{\"motivo\":\"Error de registro\"}";
    @Test @Order(44) void reversionCompletaContratosYSaldos() throws Exception {
        int c=crearClienteBusqueda("Reversion",null,"rev-cliente");
        int a=guiaCobro(c,"880001"),b=guiaCobro(c,"880002");
        String[] cuerpos={cobro(c,a,"20"),fifo(c,"100"),manual(c,"10","["+destino(b,"10")+"]")};
        var recibos=new ArrayList<HttpResponse<String>>();
        for(int i=0;i<3;i++) {var p=customer("POST","/api/cobranzas",cuerpos[i],"seller.test","rev-pago-"+i,true);assertEquals(201,p.statusCode(),p.body());recibos.add(p);}
        for(int i=0;i<3;i++) {
            var original=json.readTree(recibos.get(i).body());int p=original.get("pagoId").asInt();String ruta=rutaReversion(p);
            assertEquals(403,customer("POST",ruta,MOTIVO_REV,"seller.test","denied",true).statusCode());
            assertEquals(403,customer("POST",ruta,MOTIVO_REV,"admin.test","csrf",false).statusCode());
            assertEquals(400,customer("POST",ruta,MOTIVO_REV,"admin.test",null,true).statusCode());
            for(String invalido:List.of("{}","{\"motivo\":\"   \"}","{\"motivo\":\"x\",\"monto\":1}","{\"motivo\":\""+"x".repeat(1001)+"\"}"))
                assertEquals(400,customer("POST",ruta,invalido,"admin.test","invalid",true).statusCode());
            assertEquals(401,get(ruta,null,null).statusCode());
            var r=customer("POST",ruta,MOTIVO_REV,"admin.test","rev-"+i,true);assertEquals(201,r.statusCode(),r.body());
            assertEquals(r.body(),customer("POST",ruta,"{\"motivo\":\"  Error de registro  \"}","admin.test","rev-"+i,true).body());
            assertEquals(409,customer("POST",ruta,"{\"motivo\":\"Otro\"}","admin.test","rev-"+i,true).statusCode());
            assertEquals(409,customer("POST",ruta,MOTIVO_REV,"admin.test","rev-otra-"+i,true).statusCode());
            assertEquals(recibos.get(i).body(),customer("POST","/api/cobranzas",cuerpos[i],"seller.test","rev-pago-"+i,true).body());
            assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago a LEFT JOIN dbo.compensacion_aplicacion c ON c.aplicacion_id=a.id WHERE a.pago_id="+p+" AND (c.id IS NULL OR c.monto<>a.monto_aplicado)"));
            var hist=json.readTree(get("/api/cobranzas/"+original.get("cobranzaId").asInt(),"seller.test",password).body()).get("pago");
            assertEquals("REVERTIDO",hist.get("estado").asText());assertEquals("Error de registro",hist.get("reversion").get("motivo").asText());
            var cuenta=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());
            if(i<2)assertEquals(json.readTree(recibos.get(2).body()).get("pagoId"),cuenta.get("ultimoPago").get("pagoId"));
            else {assertTrue(cuenta.get("ultimoPago").isNull());assertEquals(200,cuenta.get("deudaPendienteTotal").asInt());assertEquals(0,cuenta.get("totalAplicado").asInt());}
        }
        assertEquals(100,json.readTree(get("/api/guias/"+a,"seller.test",password).body()).get("saldoPendiente").asInt());
        assertEquals(3,scalar("SELECT COUNT(*) FROM dbo.pago WHERE cobranza_id IN (SELECT id FROM dbo.cobranza WHERE cliente_id="+c+")"));
        var g=json.readTree(get("/api/guias/"+a,"seller.test",password).body());
        assertEquals(409,customer("PATCH","/api/guias/"+a+"/importe",importeRequest(g.get("version").asInt(),"90"),"seller.test","rev-correccion",true).statusCode());
        assertEquals(201,customer("POST","/api/cobranzas",cobro(c,a,"100"),"seller.test","rev-nuevo",true).statusCode());
        assertEquals(404,customer("POST",rutaReversion(2147483647),MOTIVO_REV,"admin.test","rev-missing",true).statusCode());
    }
    @Test @Order(45) void reversionRollbackYRestricciones() throws Exception {
        int c=crearClienteBusqueda("Reversion rollback",null,"rev-rb-client");int a=guiaCobro(c,"880010"),b=guiaCobro(c,"880011");
        var p=customer("POST","/api/cobranzas",fifo(c,"150"),"seller.test","rev-rb-pay",true);assertEquals(201,p.statusCode());
        int id=json.readTree(p.body()).get("pagoId").asInt();
        for(String table:List.of("compensacion_aplicacion","historial_cambio","operacion")) {
            String condicion=table.equals("compensacion_aplicacion")?"aplicacion_id<>(SELECT MAX(id) FROM dbo.aplicacion_pago WHERE pago_id="+id+")":table.equals("historial_cambio")?"pago_id IS NULL OR pago_id<>"+id:"tipo<>'REVERTIR_PAGO' OR recibo_json='{}'";
            // CHECK no admite subconsultas: resolver el identificador antes de crear la restricción de fallo.
            if(table.equals("compensacion_aplicacion"))condicion="aplicacion_id<>"+scalar("SELECT MAX(id) FROM dbo.aplicacion_pago WHERE pago_id="+id);
            int ops=scalar("SELECT COUNT(*) FROM dbo.operacion"),revs=scalar("SELECT COUNT(*) FROM dbo.reversion_pago"),comps=scalar("SELECT COUNT(*) FROM dbo.compensacion_aplicacion");
            String antes=get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body();
            String guiaAntes=get("/api/guias/"+a,"seller.test",password).body();
            ejecutarSql("ALTER TABLE dbo."+table+" WITH NOCHECK ADD CONSTRAINT ck_rev_failure CHECK("+condicion+")");
            try {assertEquals(500,customer("POST",rutaReversion(id),MOTIVO_REV,"admin.test","rev-rb",true).statusCode());}
            finally {ejecutarSql("ALTER TABLE dbo."+table+" DROP CONSTRAINT ck_rev_failure");}
            assertEquals(ops,scalar("SELECT COUNT(*) FROM dbo.operacion"));assertEquals(revs,scalar("SELECT COUNT(*) FROM dbo.reversion_pago"));assertEquals(comps,scalar("SELECT COUNT(*) FROM dbo.compensacion_aplicacion"));
            assertEquals(antes,get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());assertEquals(guiaAntes,get("/api/guias/"+a,"seller.test",password).body());
        }
        assertEquals(201,customer("POST",rutaReversion(id),MOTIVO_REV,"admin.test","rev-rb",true).statusCode());
        assertThrows(SQLException.class,()->ejecutarSql("INSERT dbo.reversion_pago(pago_id,operacion_id,fecha_efectiva) SELECT pago_id,operacion_id,fecha_efectiva FROM dbo.reversion_pago WHERE pago_id="+id));
        assertThrows(SQLException.class,()->ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) SELECT aplicacion_id,operacion_id,0,fecha_efectiva FROM dbo.compensacion_aplicacion"));
    }
    @Test @Order(46) void reversionConcurrencia() throws Exception {
        int c=crearClienteBusqueda("Reversion carreras",null,"rev-race-client");int a=guiaCobro(c,"880020");
        var p=customer("POST","/api/cobranzas",cobro(c,a,"100"),"seller.test","rev-race-pay",true);assertEquals(201,p.statusCode());int id=json.readTree(p.body()).get("pagoId").asInt();
        var uno=customerRequest("POST",rutaReversion(id),MOTIVO_REV,"admin.test","rev-race-a",true);
        var dos=customerRequest("POST",rutaReversion(id),MOTIVO_REV,"admin.test","rev-race-b",true);
        var r=competing(uno,dos,"SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK) WHERE id="+c);
        assertEquals(List.of(201,409),r.stream().map(HttpResponse::statusCode).sorted().toList());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.reversion_pago WHERE pago_id="+id));
        p=customer("POST","/api/cobranzas",cobro(c,a,"100"),"seller.test","rev-race-pay2",true);assertEquals(201,p.statusCode());id=json.readTree(p.body()).get("pagoId").asInt();
        uno=customerRequest("POST",rutaReversion(id),MOTIVO_REV,"admin.test","rev-race-c",true);
        dos=customerRequest("POST","/api/cobranzas",cobro(c,a,"100"),"seller.test","rev-race-new",true);
        r=competing(uno,dos,"SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK) WHERE id="+c);
        assertEquals(List.of(201,201),r.stream().map(HttpResponse::statusCode).toList());
        // C3 admite un pago sobre guía saldada. Si cobra primero genera crédito;
        // la reversión posterior reabre deuda sin consumir ese crédito automáticamente.
        var nuevo=json.readTree(r.get(1).body());
        var aplicado=nuevo.has("importeTotalAplicado")?nuevo.get("importeTotalAplicado").decimalValue():nuevo.get("importeAplicado").decimalValue();
        var credito=nuevo.has("creditoGenerado")?nuevo.get("creditoGenerado").decimalValue():new java.math.BigDecimal("0.00");
        var monto=new java.math.BigDecimal("100.00");
        assertEquals(0,monto.compareTo(aplicado.add(credito)));
        var cuenta=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());
        c5Importe(aplicado,cuenta.get("totalAplicado"));
        c5Importe(credito,cuenta.get("creditoDisponible"));
        c5Importe(monto.subtract(aplicado),cuenta.get("deudaPendienteTotal"));
        c5Importe(monto.subtract(aplicado),getJsonGuia("/api/guias/"+a).get("saldoPendiente"));
        // Se conservan los tres pagos originales de ambas carreras, dos revertidos.
        assertEquals(3,scalar("SELECT COUNT(*) FROM dbo.pago p JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id="+c));
        assertEquals(2,scalar("SELECT COUNT(*) FROM dbo.reversion_pago r JOIN dbo.pago p ON p.id=r.pago_id JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id="+c));
    }
    @Test @Order(47) void reversionReplayConcurrenteYLectores() throws Exception {
        int c=crearClienteBusqueda("Reversion lectores",null,"rev-read-client");int a=guiaCobro(c,"880030");
        var p=customer("POST","/api/cobranzas",cobro(c,a,"40"),"seller.test","rev-read-pay",true);assertEquals(201,p.statusCode());
        int id=json.readTree(p.body()).get("pagoId").asInt();String ruta=rutaReversion(id);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {assertThrows(org.springframework.security.access.AccessDeniedException.class,()->context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class).revertir(id,"service-denied",new com.lionsun.cobranzas.dto.RevertirPagoRequest("Error")));}
        finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        var cmd=customerRequest("POST",ruta,MOTIVO_REV,"admin.test","rev-read",true);
        // Una lectura real retiene S: la reversión no puede cambiar la cuenta a mitad de respuesta.
        var tx=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));tx.setReadOnly(true);
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(context.getBean(javax.sql.DataSource.class));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        final var comandoLectura=cmd;
        java.util.concurrent.CompletableFuture<HttpResponse<String>> futuro;
        try {futuro=tx.execute(status->{
            var service=context.getBean(com.lionsun.clientes.service.EstadoCuentaService.class);
            var antes=service.obtener(c);int spid=jdbc.queryForObject("SELECT @@SPID",Integer.class);
            var f=client.sendAsync(comandoLectura,HttpResponse.BodyHandlers.ofString());
            try {esperarBloqueo(spid,f);}catch(Exception e){throw new RuntimeException(e);}
            assertEquals(antes,service.obtener(c));return f;
        });} finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        assertEquals(201,futuro.get(20,java.util.concurrent.TimeUnit.SECONDS).statusCode());
        assertEquals(100,json.readTree(get("/api/guias/"+a,"seller.test",password).body()).get("saldoPendiente").asInt());
        p=customer("POST","/api/cobranzas",cobro(c,a,"40"),"seller.test","rev-read-pay2",true);assertEquals(201,p.statusCode());
        int segundo=json.readTree(p.body()).get("pagoId").asInt();
        cmd=customerRequest("POST",rutaReversion(segundo),MOTIVO_REV,"admin.test","rev-same-race",true);
        var r=competing(cmd,cmd,"SELECT id FROM dbo.operacion WITH (TABLOCKX,HOLDLOCK)");
        assertEquals(List.of(201,201),r.stream().map(HttpResponse::statusCode).toList());assertEquals(r.get(0).body(),r.get(1).body());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.reversion_pago WHERE pago_id="+segundo));
        var inactivo=customerRequest("POST",ruta,MOTIVO_REV,"inactive.test","rev-inactive",true);
        assertEquals(401,client.send(inactivo,HttpResponse.BodyHandlers.ofString()).statusCode());
        int op=scalar("SELECT operacion_id FROM dbo.cobranza WHERE id="+json.readTree(p.body()).get("cobranzaId").asInt());
        int app=scalar("SELECT id FROM dbo.aplicacion_pago WHERE pago_id="+segundo);
        assertThrows(SQLException.class,()->ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES(2147483647,"+op+",1,'2026-11-15')"));
        assertThrows(SQLException.class,()->ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) SELECT aplicacion_id,operacion_id,monto,fecha_efectiva FROM dbo.compensacion_aplicacion WHERE aplicacion_id="+app));
        // Corrupción inducida solo en base efímera: no ocultar sobrecompensación con un saldo truncado.
        ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES("+app+","+op+",1,'2026-11-15')");
        try {
            assertEquals(500,get("/api/guias/"+a,"seller.test",password).statusCode());
            assertEquals(500,get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).statusCode());
        } finally {ejecutarSql("DELETE dbo.compensacion_aplicacion WHERE aplicacion_id="+app+" AND operacion_id="+op);}
    }
    private static final String F6_RUTA="/api/admin/reportes/resumen";
    private String f6Ruta(String desde,String hasta) { return F6_RUTA+"?desde="+desde+"&hasta="+hasta; }
    private tools.jackson.databind.JsonNode f6Resumen(String desde,String hasta) throws Exception {
        var r=get(f6Ruta(desde,hasta),"admin.test",password);assertEquals(200,r.statusCode(),r.body());
        assertFalse(r.body().contains("recibo"));assertFalse(r.body().contains("password"));
        assertFalse(r.body().contains("idempotencia"));
        if(cierreFuncionalF6) cierreF6Registrar(cierreF6Evidencia,"RESUMEN periodo="+desde+".."+hasta+" datos="+r.body());
        return json.readTree(r.body());
    }
    private void f6Monto(String n,tools.jackson.databind.JsonNode nodo,String campo) { c5Importe(c5Dinero(n),nodo.get(campo)); }
    private void f6Conciliar() throws Exception {
        var ids=new ArrayList<Integer>();
        try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT id FROM dbo.cliente")) {
            while(rs.next())ids.add(rs.getInt(1));
        }
        var deuda=c5Dinero("0");var credito=c5Dinero("0");long clientes=0;
        for(int id:ids) {
            var independiente=c5Leer(id);deuda=deuda.add(independiente.deuda());credito=credito.add(independiente.credito());
            if(independiente.deuda().signum()>0)clientes++;
            var cuenta=c5Get("/api/clientes/"+id+"/estado-cuenta");
            c5Importe(independiente.deuda(),cuenta.get("deudaPendienteTotal"));c5Importe(independiente.credito(),cuenta.get("creditoDisponible"));
        }
        var resumen=f6Resumen("2026-01-01","2026-01-31").get("saldosActuales");
        c5Importe(deuda,resumen.get("deudaTotal"));c5Importe(credito,resumen.get("creditoDisponible"));
        assertEquals(clientes,resumen.get("clientesConDeuda").asLong());
        var deudores=c5Get("/api/clientes/deudores?size=100");
        assertFalse(deudores.get("hasNext").asBoolean());var suma=c5Dinero("0");
        for(var d:deudores.get("content"))suma=suma.add(d.get("deudaPendienteTotal").decimalValue());
        c5Importe(suma,resumen.get("deudaTotal"));
    }
    @Test @Order(80) void resumenF6ContratoYSnapshotObligatorio() throws Exception {
        prepararBaseVacia();
        creditoC4Bootstrap();
        assertEquals(0,scalar("SELECT snapshot_isolation_state FROM sys.databases WHERE name=DB_NAME()"));
        String ruta=f6Ruta("2026-01-01","2026-01-31");
        assertEquals(401,get(ruta,null,null).statusCode());assertEquals(401,get(ruta,"inactive.test",password).statusCode());
        assertEquals(403,get(ruta,"seller.test",password).statusCode());
        var fallo=get(ruta,"admin.test",password);assertEquals(503,fallo.statusCode());
        assertFalse(fallo.body().contains("3952"));assertFalse(fallo.body().contains("SELECT"));verificarPoolEvaluacion();
        for(String query:List.of("", "?desde=2026-01-01", "?hasta=2026-01-31",
                "?desde=2026-02-30&hasta=2026-03-01", "?desde=01-01-2026&hasta=2026-01-31",
                "?desde=2026-02-01&hasta=2026-01-31"))
            assertEquals(400,get(F6_RUTA+query,"admin.test",password).statusCode());
        habilitarSnapshotEfimero();
        var r=f6Resumen("2026-01-01","2026-01-31");
        assertEquals("America/Lima",r.get("zonaNegocio").asText());java.time.Instant.parse(r.get("consultadoEn").asText());
        assertEquals("2026-01-01",r.get("periodo").get("desde").asText());
        assertEquals(0,r.get("ventasPorEntrega").get("cantidadGuiasEntregadas").asLong());
        for(String bloque:List.of("ventasPorEntrega","movimientosVentasPeriodo","cobranzasPeriodo","saldosActuales","anulacionesPeriodo"))
            for(var valor:r.get(bloque))assertEquals(0,valor.decimalValue().signum());
        assertTrue(get(ruta,"admin.test",password).body().contains("\"deudaTotal\":0.00"));
        var servicio=context.getBean(com.lionsun.operaciones.service.ResumenAdministrativoService.class);
        try {
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",
                    org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->servicio.obtener(java.time.LocalDate.now(),java.time.LocalDate.now()));
        } finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        verificarPoolEvaluacion();
    }
    @Test @Order(81) void resumenF6CicloFinancieroYFechas() throws Exception {
        prepararBaseVacia();
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"f6-ciclo");
        int a=c5Guia(cmds,c,"960001","100.01","2026-01-01"),b=c5Guia(cmds,c,"960002","50","2026-01-31");
        var inicial=f6Resumen("2026-01-01","2026-01-31");f6Monto("150.01",inicial.get("ventasPorEntrega"),"importeVigenteActual");f6Conciliar();
        String pago1=fifo(c,"40").replace("2026-01-02","2026-01-15");
        c5Comando(cmds,"POST","/api/cobranzas",pago1,"seller.test","f6-p1",201);f6Conciliar();
        var p2=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"200"),"admin.test","f6-p2",201);
        int fuente=json.readTree(p2.recibo()).get("pagoId").asInt();f6Conciliar();
        var pagadas=f6Resumen("2026-01-01","2026-01-31");f6Monto("150.01",pagadas.get("ventasPorEntrega"),"importeVigenteActual");
        f6Monto("89.99",pagadas.get("saldosActuales"),"creditoDisponible");
        int g=c5Guia(cmds,c,"960003","60","2026-01-10");
        c5Comando(cmds,"PATCH","/api/guias/"+g,"{\"version\":0,\"motivo\":\"Entrega real\",\"fechaEntrega\":\"2026-02-01\"}","seller.test","f6-fecha",200);
        var enero=f6Resumen("2026-01-01","2026-01-31");f6Monto("150.01",enero.get("ventasPorEntrega"),"importeInicial");
        f6Monto("210.01",enero.get("movimientosVentasPeriodo"),"iniciales");
        var febrero=f6Resumen("2026-02-01","2026-02-28");f6Monto("60",febrero.get("ventasPorEntrega"),"importeInicial");f6Monto("0",febrero.get("movimientosVentasPeriodo"),"iniciales");
        c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"20"),"seller.test","f6-c4",201);f6Conciliar();
        corregirConPagos(cmds,a,"80.01","f6-cor1");corregirConPagos(cmds,a,"70.01","f6-cor2");f6Conciliar();
        var anulacion=c5Comando(cmds,"POST",anulacionRuta(a),anulacionBody(a),"admin.test","f6-anular",201);
        String hoy=json.readTree(anulacion.recibo()).get("fechaEfectiva").asText();assertFalse(hoy.startsWith("2026-01"));f6Conciliar();
        enero=f6Resumen("2026-01-01","2026-01-31");
        f6Monto("150.01",enero.get("ventasPorEntrega"),"importeInicial");f6Monto("-30",enero.get("ventasPorEntrega"),"correccionesNetasAcumuladas");
        f6Monto("70.01",enero.get("ventasPorEntrega"),"anulacionesAcumuladas");f6Monto("50",enero.get("ventasPorEntrega"),"importeVigenteActual");
        assertEquals(2,enero.get("ventasPorEntrega").get("cantidadGuiasEntregadas").asLong());
        var actual=f6Resumen(hoy,hoy);f6Monto("30",actual.get("movimientosVentasPeriodo"),"abonosCorreccion");
        c5Comando(cmds,"POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","f6-revertir",201);f6Conciliar();
        enero=f6Resumen("2026-01-01","2026-01-31");f6Monto("240",enero.get("cobranzasPeriodo"),"bruto");f6Monto("0",enero.get("cobranzasPeriodo"),"reversiones");
        actual=f6Resumen(hoy,hoy);f6Monto("0",actual.get("cobranzasPeriodo"),"bruto");f6Monto("200",actual.get("cobranzasPeriodo"),"reversiones");f6Monto("-200",actual.get("cobranzasPeriodo"),"neto");
        f6Monto("-100.01",actual.get("movimientosVentasPeriodo"),"neto");
        assertEquals(1,actual.get("anulacionesPeriodo").get("cantidad").asLong());
        assertEquals(2,actual.get("saldosActuales").get("guiasNoAnuladas").asLong());
        c5Comando(cmds,"PATCH","/api/clientes/"+c+"/estado","{\"version\":0,\"activo\":false,\"motivo\":\"Baja\"}","admin.test","f6-inactivo",200);
        f6Conciliar();verificarPoolEvaluacion();
    }

    @Test @Order(82) void resumenF6IntegridadGlobalFueraDePeriodo() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"f6-integridad");
        int g=c5Guia(cmds,c,"960010","100.01","2026-01-01");
        var p=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"100.01"),"seller.test","f6-integridad-pago",201);
        int pago=json.readTree(p.recibo()).get("pagoId").asInt();
        int app=scalar("SELECT id FROM dbo.aplicacion_pago WHERE pago_id="+pago);
        int op=scalar("SELECT operacion_alta_id FROM dbo.venta WHERE id="+g);
        var alterar=List.of(
            "UPDATE dbo.ajuste SET tipo='CORRECCION_CARGO' WHERE venta_id="+g+" AND tipo='INICIAL'",
            "INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES("+app+","+op+",100.02,'2026-01-02')",
            "INSERT dbo.reversion_pago(pago_id,operacion_id,fecha_efectiva) VALUES("+pago+","+op+",'2026-01-02')",
            "UPDATE dbo.venta SET operacion_anulacion_id="+op+" WHERE id="+g,
            "UPDATE dbo.ajuste SET monto=50 WHERE venta_id="+g+" AND tipo='INICIAL'");
        var restaurar=List.of(
            "UPDATE dbo.ajuste SET tipo='INICIAL' WHERE venta_id="+g+" AND tipo='CORRECCION_CARGO'",
            "DELETE dbo.compensacion_aplicacion WHERE aplicacion_id="+app+" AND operacion_id="+op,
            "DELETE dbo.reversion_pago WHERE pago_id="+pago,
            "UPDATE dbo.venta SET operacion_anulacion_id=NULL WHERE id="+g,
            "UPDATE dbo.ajuste SET monto=100.01 WHERE venta_id="+g+" AND tipo='INICIAL'");
        for(int i=0;i<alterar.size();i++) {
            ejecutarSql(alterar.get(i));
            try {
                var error=get(f6Ruta("1900-01-01","1900-01-01"),"admin.test",password);
                assertEquals(500,error.statusCode());assertFalse(error.body().contains("SELECT"));assertFalse(error.body().contains("Exception"));
            } finally {ejecutarSql(restaurar.get(i));}
            f6Resumen("1900-01-01","1900-01-01");verificarPoolEvaluacion();
        }
        f6Conciliar();
    }
    @Test @Order(83) void resumenF6SnapshotFrenteACobranzaConfirmada() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"f6-snapshot");
        c5Guia(cmds,c,"960020","100.01","2026-01-01");
        var antes=f6Resumen("2026-01-01","2026-01-31");guardaEsperas.exigirSinEsperas();
        var leido=new java.util.concurrent.CountDownLatch(1);var liberar=new java.util.concurrent.CountDownLatch(1);
        var proxy=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.operaciones.repository.ResumenAdministrativoRepository.class);
        var unaVez=new java.util.concurrent.atomic.AtomicBoolean();
        org.aopalliance.intercept.MethodInterceptor pausa=inv->{
            if(inv.getMethod().getName().equals("consultar") && unaVez.compareAndSet(false,true)) {
                var em=org.springframework.orm.jpa.EntityManagerFactoryUtils.getTransactionalEntityManager(context.getBean(EntityManagerFactory.class));
                assertNotNull(em);
                assertEquals(5,((Number)em.createNativeQuery("SELECT transaction_isolation_level FROM sys.dm_exec_sessions WHERE session_id=@@SPID",Integer.class).getSingleResult()).intValue());
                // Establecer la instantánea leyendo datos ANTES del commit del escritor.
                em.createNativeQuery("SELECT COUNT_BIG(*) FROM dbo.pago",Long.class).getSingleResult();
                leido.countDown();assertTrue(liberar.await(20,java.util.concurrent.TimeUnit.SECONDS));
            }
            return inv.proceed();
        };
        var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor(pausa);proxy.addAdvisor(0,advisor);
        java.util.concurrent.CompletableFuture<HttpResponse<String>> lector=null;
        try {
            lector=java.util.concurrent.CompletableFuture.supplyAsync(()->{
                try {return get(f6Ruta("2026-01-01","2026-01-31"),"admin.test",password);}
                catch(Exception e){throw new java.util.concurrent.CompletionException(e);}
            });
            assertTrue(leido.await(10,java.util.concurrent.TimeUnit.SECONDS));
            c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"40.01"),"seller.test","f6-snapshot-pago",201);
            assertFalse(lector.isDone());liberar.countDown();
            var response=lector.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,response.statusCode(),response.body());
            var durante=json.readTree(response.body());
            assertEquals(antes.get("saldosActuales"),durante.get("saldosActuales"));
            assertEquals(antes.get("cobranzasPeriodo"),durante.get("cobranzasPeriodo"));
        } finally {
            liberar.countDown();
            try {if(lector!=null)lector.get(20,java.util.concurrent.TimeUnit.SECONDS);}
            finally {proxy.removeAdvisor(advisor);}
        }
        guardaEsperas.exigirSinEsperas();
        var despues=f6Resumen("2026-01-01","2026-01-31");
        c5Importe(antes.get("cobranzasPeriodo").get("bruto").decimalValue().add(c5Dinero("40.01")),despues.get("cobranzasPeriodo").get("bruto"));
        c5Importe(antes.get("saldosActuales").get("deudaTotal").decimalValue().subtract(c5Dinero("40.01")),despues.get("saldosActuales").get("deudaTotal"));
        f6Conciliar();verificarPoolEvaluacion();
    }

    @FunctionalInterface private interface PasoCierreF6<T> { T ejecutar() throws Exception; }
    private Path cierreF6Evidencia=Path.of("target/f6-calentamiento-etapas.txt");
    private Path cierreF6Diagnostico=Path.of("target/f6-calentamiento-diagnostico.txt");
    private boolean cierreF6IncluirDeudores;
    private final java.util.concurrent.atomic.AtomicBoolean cierreF6CapturaUnica=new java.util.concurrent.atomic.AtomicBoolean();
    private boolean cierreF6Activo;
    private tools.jackson.databind.JsonNode cierreF6CsrfInicial;
    private String cierreF6CookieInicial;

    private String cierreF6CookieCsrf() throws Exception {
        return Arrays.stream(cookieSesion("admin.test",password).split("; "))
            .filter(c->c.startsWith("XSRF-TOKEN=")).map(c->c.substring("XSRF-TOKEN=".length()))
            .findFirst().orElse(null);
    }
    private tools.jackson.databind.JsonNode cierreF6ValidarToken(HttpResponse<String> respuesta) throws Exception {
        assertEquals(200,respuesta.statusCode(),"Fallo al obtener CSRF real");
        var token=json.readTree(respuesta.body());
        for(String campo:List.of("headerName","parameterName","token"))
            assertTrue(token.hasNonNull(campo) && token.get(campo).isTextual() && !token.get(campo).asText().isBlank(),"Respuesta CSRF invalida");
        var cookie=cierreF6CookieCsrf();assertTrue(cookie!=null && !cookie.isBlank(),"Falta cookie CSRF");
        return token;
    }
    private tools.jackson.databind.JsonNode cierreF6Token(String usuario) throws Exception {
        guardaEsperas.exigirSinEsperas();
        var inicial=cierreF6CsrfInicial;var cookie=cierreF6CookieInicial;
        cierreF6CsrfInicial=null;cierreF6CookieInicial=null; // Una sola reutilización y sin cruzar identidad.
        if(inicial!=null && usuario.equals("admin.test") && Objects.equals(cookie,cierreF6CookieCsrf())) {
            if(diagnosticoGetF6) getF6Evento("CSRF_INICIAL_REUTILIZADO mismo usuario y cookie");
            else cierreF6Registrar(cierreF6Evidencia,"CSRF_INICIAL_REUTILIZADO mismo usuario y cookie");
            return inicial;
        }
        var respuesta=get("/api/auth/csrf",usuario,password); // Guarda10s evaluada antes de devolver el GET.
        guardaEsperas.exigirSinEsperas();
        return cierreF6ValidarToken(respuesta);
    }
    private void cierreF6PrimerHttp() throws Exception {
        guardaEsperas.exigirSinEsperas();
        assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
        long inicio=System.nanoTime();long presupuesto=java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        long duracion=-1;
        java.util.concurrent.CompletableFuture<HttpResponse<String>> pendiente=null;
        boolean aprobado=false;
        try {
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/auth/csrf"))
                .header("Cookie",cookieSesion("admin.test",password)).GET().build();
            // Preparación explícita: no usa get(), no altera ni limpia GuardaEsperas financiera.
            pendiente=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
            long restante=presupuesto-(System.nanoTime()-inicio);
            assertTrue(restante>0,"Presupuesto inicial HTTP agotado");
            var respuesta=pendiente.get(restante,java.util.concurrent.TimeUnit.NANOSECONDS);
            var token=cierreF6ValidarToken(respuesta);
            guardaEsperas.exigirSinEsperas();
            cierreF6CsrfInicial=token;cierreF6CookieInicial=cierreF6CookieCsrf();
            duracion=System.nanoTime()-inicio;
            assertTrue(duracion<presupuesto,"Primer HTTP alcanzo el presupuesto de20000ms");aprobado=true;
        } finally {
            if(pendiente!=null && !pendiente.isDone())pendiente.cancel(true);
            if(!aprobado){cierreF6CsrfInicial=null;cierreF6CookieInicial=null;}
            if(duracion<0)duracion=System.nanoTime()-inicio;
            cierreF6Registrar(cierreF6Evidencia,"PRIMER_HTTP presupuestoMs=20000 duracionMs="
                +java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(duracion)+" aprobado="+aprobado);
        }
    }
    private void cierreF6Registrar(Path archivo,String texto) throws java.io.IOException {
        Files.writeString(archivo,java.time.Instant.now()+" "+texto+System.lineSeparator(),
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
    }
    private void cierreF6RegistrarHttp(String metodo,String ruta,HttpResponse<String> respuesta,long inicio) throws java.io.IOException {
        cierreF6Registrar(cierreF6Evidencia,"HTTP_FIN metodo="+metodo+" ruta="+ruta+" status="
                +(respuesta==null?"SIN_RESPUESTA":respuesta.statusCode())+" duracionNs="+(System.nanoTime()-inicio)
                +" guarda="+guardaEsperas.primeraIncidencia());
        if(respuesta!=null && respuesta.statusCode()>=400) {
            String cuerpo=respuesta.body();String minusculas=cuerpo.toLowerCase(Locale.ROOT);
            boolean sensible=List.of("password","recibo","clave","idempotencia","secret").stream().anyMatch(minusculas::contains);
            cierreF6Registrar(cierreF6Evidencia,"ERROR_HTTP cuerpo="+(sensible?"OMITIDO_POR_SEGURIDAD":cuerpo));
        }
    }
    private <T> T cierreF6Paso(String nombre,java.time.LocalDate dia,
            java.util.concurrent.ScheduledExecutorService observador,PasoCierreF6<T> accion) throws Exception {
        guardaEsperas.exigirSinEsperas();
        assertEquals(dia,java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")),"Cambio inesperado de dia");
        assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
        long inicio=System.nanoTime();cierreF6Registrar(cierreF6Evidencia,"INICIO "+nombre);
        // Una captura ligera por ejecución; no SQL diagnóstico ni volcados globales de hilos.
        var muestra=observador.schedule(()->cierreF6Capturar(nombre),10,java.util.concurrent.TimeUnit.SECONDS);
        try {
            T resultado=accion.ejecutar();
            guardaEsperas.exigirSinEsperas();
            assertEquals(dia,java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")),"Cambio inesperado de dia");
            cierreF6Registrar(cierreF6Evidencia,"APROBADO "+nombre);
            return resultado;
        } catch(Exception | AssertionError e) {
            cierreF6Registrar(cierreF6Evidencia,"INCIDENTE "+nombre+" tipo="+e.getClass().getSimpleName()
                    +" guarda="+guardaEsperas.primeraIncidencia());
            cierreF6Capturar(nombre+":incidente");
            throw e;
        } finally {
            muestra.cancel(false);
            cierreF6Registrar(cierreF6Evidencia,"FIN "+nombre+" duracionMs="
                    +java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-inicio));
        }
    }
    private void cierreF6Capturar(String etapa) {
        if(!cierreF6CapturaUnica.compareAndSet(false,true))return;
        long inicio=System.nanoTime();
        // Captura local ligera, sin conexiones SQL, volcados globales ni esperas externas.
        var salida=new StringBuilder("ETAPA ").append(etapa).append(" pid=").append(ProcessHandle.current().pid()).append('\n');
        try {
            var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
            salida.append("Hikari active=").append(pool.getActiveConnections()).append(" idle=").append(pool.getIdleConnections())
                    .append(" total=").append(pool.getTotalConnections()).append(" esperando=").append(pool.getThreadsAwaitingConnection()).append('\n');
            salida.append("primeraIncidencia=").append(guardaEsperas.primeraIncidencia()).append('\n');
            cierreF6Registrar(cierreF6Diagnostico,salida.toString());
        } catch(Exception | AssertionError fallo) {
            try {cierreF6Registrar(cierreF6Diagnostico,"Diagnostico no disponible etapa="+etapa+" tipo="+fallo.getClass().getSimpleName());}
            catch(java.io.IOException ignorada) { /* La excepción original del escenario conserva prioridad. */ }
        } finally {
            try {cierreF6Registrar(cierreF6Diagnostico,"CAPTURA_FIN duracionNs="+(System.nanoTime()-inicio));}
            catch(java.io.IOException ignorada) { /* No sustituir el error original. */ }
        }
    }
    private void cierreF6Fecha(tools.jackson.databind.JsonNode recibo,String campo,java.time.LocalDate fecha) {
        assertEquals(fecha.toString(),recibo.get(campo).asText());
        assertEquals(fecha,java.time.Instant.parse(recibo.get("registradoEn").asText()).atZone(java.time.ZoneId.of("America/Lima")).toLocalDate());
    }
    private void cierreF6Auditar(List<ComandoC5> comandos) throws Exception {
        guardaEsperas.exigirSinEsperas();
        try(var etapa=etapaPrueba("JDBC:auditoria-cierre-F6")){c5Trazas(comandos);}
        guardaEsperas.exigirSinEsperas();
    }
    private void cierreF6ValidarPreparacionHttp() throws Exception {
        assertEquals(0,scalar("SELECT (SELECT COUNT(*) FROM dbo.cliente)+(SELECT COUNT(*) FROM dbo.venta)+(SELECT COUNT(*) FROM dbo.ajuste)+(SELECT COUNT(*) FROM dbo.pago)+(SELECT COUNT(*) FROM dbo.cobranza)+(SELECT COUNT(*) FROM dbo.aplicacion_pago)+(SELECT COUNT(*) FROM dbo.compensacion_aplicacion)+(SELECT COUNT(*) FROM dbo.reversion_pago)+(SELECT COUNT(*) FROM dbo.operacion)"));
        var ds=context.getBean(javax.sql.DataSource.class);
        try(var etapa=etapaPrueba("JDBC:disponibilidad-HTTP-sin-transacciones");var a=ds.getConnection();var b=ds.getConnection();var c=ds.getConnection()) {
            for(var conn:List.of(a,b,c)) {
                assertTrue(conn.getAutoCommit());
                try(var st=conn.createStatement();var rs=st.executeQuery("SELECT @@TRANCOUNT")) {assertTrue(rs.next());assertEquals(0,rs.getInt(1));}
            }
        }
        guardaEsperas.exigirSinEsperas();creditoC4Pool();
    }
    private void cierreF6Comprobar(int cliente,int g1,int g2,java.time.LocalDate desde,java.time.LocalDate hasta,
            java.time.LocalDate dia,String deuda,String credito,String aplicado,String vigente,
            String abono,String anulacion,String netoVentas,boolean revertido,int activas,long version1,long version2) throws Exception {
        var p=f6Resumen(desde.toString(),hasta.toString());var q=f6Resumen(dia.toString(),dia.toString());
        var entrega=p.get("ventasPorEntrega");f6Monto("150.01",entrega,"importeInicial");
        f6Monto(new java.math.BigDecimal(abono).negate().toPlainString(),entrega,"correccionesNetasAcumuladas");
        f6Monto(anulacion,entrega,"anulacionesAcumuladas");f6Monto(vigente,entrega,"importeVigenteActual");
        assertEquals(2,entrega.get("cantidadGuiasEntregadas").asInt());
        var mp=p.get("movimientosVentasPeriodo");f6Monto("150.01",mp,"iniciales");f6Monto("150.01",mp,"neto");
        for(String campo:List.of("cargosCorreccion","abonosCorreccion","anulaciones"))f6Monto("0",mp,campo);
        var mq=q.get("movimientosVentasPeriodo");f6Monto("0",mq,"iniciales");f6Monto("0",mq,"cargosCorreccion");
        f6Monto(abono,mq,"abonosCorreccion");f6Monto(anulacion,mq,"anulaciones");f6Monto(netoVentas,mq,"neto");
        f6Monto("200.02",p.get("cobranzasPeriodo"),"bruto");f6Monto("0",p.get("cobranzasPeriodo"),"reversiones");f6Monto("200.02",p.get("cobranzasPeriodo"),"neto");
        f6Monto("0",q.get("cobranzasPeriodo"),"bruto");f6Monto(revertido?"200.02":"0",q.get("cobranzasPeriodo"),"reversiones");f6Monto(revertido?"-200.02":"0",q.get("cobranzasPeriodo"),"neto");
        for(var vista:List.of(p,q)) {
            f6Monto(deuda,vista.get("saldosActuales"),"deudaTotal");f6Monto(credito,vista.get("saldosActuales"),"creditoDisponible");
            assertEquals(activas,vista.get("saldosActuales").get("guiasNoAnuladas").asInt());
            assertEquals(1,vista.get("saldosActuales").get("clientesConDeuda").asInt());
        }
        assertEquals(0,p.get("anulacionesPeriodo").get("cantidad").asInt());
        assertEquals(activas==1?1:0,q.get("anulacionesPeriodo").get("cantidad").asInt());
        var r=cierreF6ConciliarC5(cliente,g1,g2,deuda,credito,aplicado,vigente,revertido);
        // false = principal: mantiene exactamente la lectura y todas sus assertions aprobadas.
        // true = complementaria: deudores no depende de una lectura de estado de cuenta.
        if(!cierreF6IncluirDeudores) {
            var cuenta=c5Get("/api/clientes/"+cliente+"/estado-cuenta");f6Monto(deuda,cuenta,"deudaPendienteTotal");f6Monto(credito,cuenta,"creditoDisponible");
            f6Monto(aplicado,cuenta,"totalAplicado");f6Monto(vigente,cuenta,"importeVigenteTotal");assertEquals(1,cuenta.get("cantidadGuiasPendientes").asInt());
        }
        if(cierreF6IncluirDeudores)cierreF6ConciliarDeudores(cliente,deuda);
        var detalle1=c5Get("/api/guias/"+g1);var detalle2=c5Get("/api/guias/"+g2);
        assertEquals(version1,detalle1.get("version").asLong());assertEquals(version2,detalle2.get("version").asLong());
        assertEquals(desde.toString(),detalle1.get("fechaEntrega").asText());assertEquals(desde.toString(),detalle2.get("fechaEntrega").asText());
        if(activas==1) {assertEquals(c5Dinero("0"),r.guias().get(g1).vigente());assertEquals(c5Dinero("0"),r.guias().get(g1).aplicado());}
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.pago"));assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.cobranza"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.cliente"));assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE tipo='REGISTRAR_COBRANZA'"));
        cierreF6Registrar(cierreF6Evidencia,"CONCILIACION_APROBADA deuda="+deuda+" credito="+credito+" aplicado="+aplicado
                +" ventaVigenteP="+vigente+" movimientoVentasQ="+netoVentas+" revertido="+revertido
                +" guiasNoAnuladas="+activas+" clientesConDeuda=1 C5_versiones=true cuentaVerificada="+!cierreF6IncluirDeudores
                +" deudoresVerificados="+cierreF6IncluirDeudores);
    }
    private com.lionsun.testsupport.ConciliacionFinanciera.Resultado cierreF6ConciliarC5(
            int cliente,int g1,int g2,String deuda,String credito,String aplicado,String vigente,boolean revertido) throws Exception {
        var r=c5Leer(cliente); // Filas originales; no depende de los agregados de F6-A.
        com.lionsun.testsupport.ConciliacionFinanciera.comprobar(r,deuda,credito);
        assertEquals(c5Dinero(aplicado),r.aplicado());assertEquals(c5Dinero(vigente),r.obligaciones());
        assertEquals(c5Dinero("200.02"),r.originales());assertEquals(c5Dinero(revertido?"200.02":"0"),r.revertidos());
        assertEquals(c5Dinero(revertido?"0":"200.02"),r.aplicado().add(r.credito()));
        assertEquals(c5Dinero("0"),r.guias().get(g1).saldo());assertEquals(c5Dinero(deuda),r.guias().get(g2).saldo());
        cierreF6Registrar(cierreF6Evidencia,"C5_APROBADO deuda="+deuda+" credito="+credito+" aplicado="+aplicado+" obligacion="+vigente);
        return r;
    }
    private void cierreF6ConciliarDeudores(int cliente,String deuda) throws Exception {
        var deudores=c5Get("/api/clientes/deudores?size=100");assertFalse(deudores.get("hasNext").asBoolean());
        assertEquals(1,deudores.get("content").size());f6Monto(deuda,deudores.get("content").get(0),"deudaPendienteTotal");
        assertEquals(cliente,deudores.get("content").get(0).get("clienteId").asInt());
    }
    // Un delegado nuevo por método: cierre completo incluso si start() falla parcialmente.
    void ejecutarCierreF6Aislado(boolean incluirDeudores) throws Exception {
        cierreFuncionalF6=true;
        try { start();cierreF6EjecutarEscenario(incluirDeudores); }
        finally { stop(); }
    }
    private void cierreF6EjecutarEscenario(boolean incluirDeudores) throws Exception {
        cierreF6IncluirDeudores=incluirDeudores;
        String prefijo="target/f6-"+(incluirDeudores?"conciliacion-deudores-":"funcional-")+UUID.randomUUID();
        cierreF6Evidencia=Path.of(prefijo+"-etapas.txt");cierreF6Diagnostico=Path.of(prefijo+"-diagnostico.txt");
        if(cierreFuncionalF6)assertFalse(Files.exists(cierreF6Evidencia),"No sobrescribir ni repetir una ejecución funcional previa");
        Files.writeString(cierreF6Evidencia,"");Files.writeString(cierreF6Diagnostico,"");
        var q=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima"));
        var mes=java.time.YearMonth.from(q).minusMonths(1);var p=mes.atDay(1);var hasta=mes.atEndOfMonth();
        var observador=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"f6-cierre-observador");t.setDaemon(true);return t;});
        var cmds=new ArrayList<ComandoC5>();
        try {
            cierreF6Activo=true;
            cierreF6Paso("preparar-identidades",q,observador,()->{
                assertTrue(users().findAll().isEmpty());
                context.getBean(PrimerAdministradorService.class).crear("Administrador cierre F6","admin.test",password);
                users().saveAndFlush(Usuario.builder().nombre("Vendedor cierre F6").username("seller.test")
                    .passwordHash(context.getBean(PasswordEncoder.class).encode(password)).rol(RolUsuario.VENDEDOR).activo(true).build());
                habilitarSnapshotEfimero();return null;
            });
            cierreF6Paso("primer-HTTP-admin-preparacion-20s",q,observador,()->{cierreF6PrimerHttp();return null;});
            cierreF6Paso("validar-preparacion-HTTP",q,observador,()->{cierreF6ValidarPreparacionHttp();return null;});
            int c=cierreF6Paso("crear-cliente",q,observador,()->json.readTree(c5Comando(cmds,"POST","/api/clientes",
                "{\"nombre\":\"f6-cierre-cliente\"}","admin.test","f6-cierre-cliente",201).recibo()).get("cliente").get("id").asInt());
            int g1=cierreF6Paso("crear-G1",q,observador,()->c5Guia(cmds,c,"960101","100.01",p.toString()));
            var pago=cierreF6Paso("ingreso-original",q,observador,()->c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"200.02").replace("2026-01-02",p.toString()),"seller.test","f6-cierre-pago",201));
            var rp=json.readTree(pago.recibo());int fuente=rp.get("pagoId").asInt();
            assertEquals(p.toString(),rp.get("fechaPago").asText());cierreF6Fecha(rp,"fechaAplicacion",q);
            f6Monto("100.01",rp,"importeTotalAplicado");f6Monto("100.01",rp,"creditoGenerado");
            int g2=cierreF6Paso("crear-G2",q,observador,()->c5Guia(cmds,c,"960102","50",p.toString()));
            cierreF6Paso("comprobar-preparacion",q,observador,()->{cierreF6Comprobar(c,g1,g2,p,hasta,q,"50","100.01","100.01","150.01","0","0","0",false,2,1,0);return null;});
            cierreF6Registrar(cierreF6Evidencia,"FECHAS_VERIFICADAS_ANTES_C4 P="+mes+" Q="+q);
            var c4=cierreF6Paso("C4",q,observador,()->c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g2,"30"),"seller.test","f6-cierre-c4",201));
            var rc4=json.readTree(c4.recibo());cierreF6Fecha(rc4,"fechaEfectiva",q);f6Monto("30",rc4,"importeTotalAplicado");assertEquals(1,rc4.get("aplicaciones").size());
            cierreF6Paso("conciliar-C4",q,observador,()->{cierreF6Comprobar(c,g1,g2,p,hasta,q,"20","70.01","130.01","150.01","0","0","0",false,2,1,1);cierreF6Auditar(List.of(c4));return null;});
            var correccion=cierreF6Paso("correccion",q,observador,()->c5Comando(cmds,"PATCH","/api/guias/"+g1+"/importe",importeRequest(1,"80.01"),"admin.test","f6-cierre-corregir",200));
            var rc=json.readTree(correccion.recibo());cierreF6Fecha(rc,"fechaEfectiva",q);f6Monto("20",rc,"creditoLiberado");
            assertEquals(1,rc.get("compensaciones").size());f6Monto("20",rc.get("compensaciones").get(0),"monto");
            cierreF6Paso("conciliar-correccion",q,observador,()->{cierreF6Comprobar(c,g1,g2,p,hasta,q,"20","90.01","110.01","130.01","20","0","-20",false,2,2,1);cierreF6Auditar(List.of(correccion));return null;});
            var anulacion=cierreF6Paso("anulacion",q,observador,()->c5Comando(cmds,"POST",anulacionRuta(g1),"{\"version\":2,\"motivo\":\"Anular guia cierre F6\"}","admin.test","f6-cierre-anular",201));
            var ra=json.readTree(anulacion.recibo());cierreF6Fecha(ra,"fechaEfectiva",q);f6Monto("80.01",ra,"importeAjuste");f6Monto("80.01",ra,"creditoLiberado");
            assertEquals(1,ra.get("compensaciones").size());f6Monto("80.01",ra.get("compensaciones").get(0),"monto");
            cierreF6Paso("conciliar-anulacion",q,observador,()->{cierreF6Comprobar(c,g1,g2,p,hasta,q,"20","170.02","30","50","20","80.01","-100.01",false,1,3,1);cierreF6Auditar(List.of(anulacion));return null;});
            var reversion=cierreF6Paso("reversion-C2",q,observador,()->c5Comando(cmds,"POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","f6-cierre-revertir",201));
            var rr=json.readTree(reversion.recibo());cierreF6Fecha(rr,"fechaEfectiva",q);f6Monto("200.02",rr,"montoRevertido");
            assertEquals(1,rr.get("aplicaciones").size());f6Monto("30",rr.get("aplicaciones").get(0),"montoCompensado");
            cierreF6Paso("conciliar-reversion",q,observador,()->{cierreF6Comprobar(c,g1,g2,p,hasta,q,"50","0","0","50","20","80.01","-100.01",true,1,4,2);cierreF6Auditar(List.of(reversion));return null;});
            cierreF6Paso("auditoria-versiones-recursos",q,observador,()->{
                cierreF6Auditar(cmds);
                assertEquals(2,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago"));assertEquals(3,scalar("SELECT COUNT(*) FROM dbo.compensacion_aplicacion"));
                assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.reversion_pago WHERE pago_id="+fuente));
                assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+g1+" AND tipo='CORRECCION_ABONO' AND monto=20.00"));
                assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+g1+" AND tipo='ANULACION' AND monto=80.01"));
                var estado=c5Get("/api/guias/"+g1);assertEquals("ANULADA",estado.get("estado").asText());f6Monto("0",estado,"importeVigente");f6Monto("0",estado,"saldoPendiente");
                verificarPoolEvaluacion();creditoC4Pool();return null;
            });
            cierreF6Registrar(cierreF6Evidencia,"VERIFICACION_COMPLETADA P="+mes+" Q="+q
                    +" cobertura="+(incluirDeudores?"CONCILIACION_COMPLEMENTARIA_DEUDORES":"FUNCIONAL_F6_C5_SIN_DEUDORES")
                    +" latenciaSinIncidencias="+(guardaEsperas.primeraIncidencia()==null));
        } catch(Exception | AssertionError incidente) {
            cierreF6Registrar(cierreF6Evidencia,"ESCENARIO_DETENIDO tipo="+incidente.getClass().getSimpleName()
                    +" resultadoFuncional=INCOMPLETO incidenciaLatencia="+guardaEsperas.primeraIncidencia());
            cierreF6Capturar("escenario-detenido");throw incidente;
        } finally {
            cierreF6Activo=false;cierreF6CsrfInicial=null;cierreF6CookieInicial=null;cierreF6IncluirDeudores=false;
            observador.shutdownNow();assertTrue(observador.awaitTermination(5,java.util.concurrent.TimeUnit.SECONDS),"Observador pendiente de cierre");
        }
    }

    // Diagnóstico opt-in: no SQL ni barreras en la conexión financiera. Los demás métodos conservan su recorrido.
    private static final class MedicionGetF6 {
        final Path archivo;
        MedicionGetF6(boolean funcional) {archivo=Path.of("target/"+(funcional?"f6-funcional-":"f6-get-")+UUID.randomUUID()+".txt");}
        final java.util.concurrent.atomic.AtomicInteger llamadas=new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicBoolean captura=new java.util.concurrent.atomic.AtomicBoolean();
        volatile boolean httpActivo;
        volatile Thread hiloRepository;
        volatile long arranqueInicio,httpInicio,httpFin,repositoryInicio,repositoryFin,validacionFin,servicioFin;
    }
    private static final class RelojGetF6 extends java.time.Clock {
        private final java.time.Clock delegado;
        private final MedicionGetF6 medicion;
        RelojGetF6(java.time.Clock delegado,MedicionGetF6 medicion) {this.delegado=delegado;this.medicion=medicion;}
        @Override public java.time.ZoneId getZone() {return delegado.getZone();}
        @Override public java.time.Clock withZone(java.time.ZoneId zona) {return new RelojGetF6(delegado.withZone(zona),medicion);}
        @Override public java.time.Instant instant() {
            // construir() evalúa clock.instant() después de todas sus validaciones financieras.
            // El intervalo incluye getters de proyección y construcción de DTO previos, excluye commit y serialización.
            if(medicion.httpActivo && Thread.currentThread()==medicion.hiloRepository
                    && medicion.repositoryFin!=0 && medicion.validacionFin==0)
                medicion.validacionFin=System.nanoTime();
            return delegado.instant(); // Mismo reloj y valor real; no fechas ficticias ni cambios en fórmulas.
        }
    }
    private synchronized void getF6Evento(String texto) {
        try { Files.writeString(medicionGetF6.archivo,java.time.Instant.now()+" "+texto+System.lineSeparator(),
                StandardOpenOption.CREATE,StandardOpenOption.APPEND); }
        catch(java.io.IOException e) {throw new java.io.UncheckedIOException(e);}
    }
    private <T> T getF6Preparar(String nombre,PasoCierreF6<T> accion) throws Exception {
        guardaEsperas.exigirSinEsperas();
        assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
        long inicio=System.nanoTime();getF6Evento("PREPARACION_INICIO etapa="+nombre);
        try { T resultado=accion.ejecutar();guardaEsperas.exigirSinEsperas();return resultado; }
        finally {getF6Evento("PREPARACION_FIN etapa="+nombre+" duracionNs="+(System.nanoTime()-inicio)
                +" incidencia="+guardaEsperas.primeraIncidencia());}
    }
    private void getF6PrimerHttp() throws Exception {
        long inicio=System.nanoTime();boolean aprobado=false;
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/auth/csrf"))
                .header("Cookie",cookieSesion("admin.test",password)).GET().build();
        var pendiente=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
        try {
            long restante=java.util.concurrent.TimeUnit.SECONDS.toNanos(20)-(System.nanoTime()-inicio);
            assertTrue(restante>0);
            var respuesta=pendiente.get(restante,java.util.concurrent.TimeUnit.NANOSECONDS);
            getF6Evento("PRIMER_HTTP status="+respuesta.statusCode());
            cierreF6CsrfInicial=cierreF6ValidarToken(respuesta);cierreF6CookieInicial=cierreF6CookieCsrf();
            long duracion=System.nanoTime()-inicio;
            assertTrue(duracion<java.util.concurrent.TimeUnit.SECONDS.toNanos(20));aprobado=true;
        } finally {
            if(!pendiente.isDone())pendiente.cancel(true);
            if(!aprobado){cierreF6CsrfInicial=null;cierreF6CookieInicial=null;}
            getF6Evento("PRIMER_HTTP_FIN duracionNs="+(System.nanoTime()-inicio)+" aprobado="+aprobado+" presupuestoMs=20000");
        }
    }
    private void getF6Observar(java.util.concurrent.ExecutorService consulta) {
        if(!medicionGetF6.httpActivo || !medicionGetF6.captura.compareAndSet(false,true))return;
        long inicio=System.nanoTime();java.util.concurrent.Future<String> pendiente=null;
        try {
            var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
            getF6Evento("OBSERVADOR_INICIO presupuestoMs=3000 active="+pool.getActiveConnections()+" idle="
                    +pool.getIdleConnections()+" pending="+pool.getThreadsAwaitingConnection());
            var hilo=medicionGetF6.hiloRepository;
            if(hilo!=null) {
                var traza=Arrays.stream(hilo.getStackTrace()).limit(48).map(StackTraceElement::toString).toList();
                getF6Evento("HILO_REPOSITORY nombre="+hilo.getName()+" estado="+hilo.getState()+" traza="+traza);
            }
            pendiente=consulta.submit(()->getF6MuestraSql());
            long restante=java.util.concurrent.TimeUnit.SECONDS.toNanos(3)-(System.nanoTime()-inicio);
            if(restante<=0)throw new java.util.concurrent.TimeoutException();
            getF6Evento(pendiente.get(restante,java.util.concurrent.TimeUnit.NANOSECONDS));
        } catch(Exception e) {getF6Evento("OBSERVADOR_INCOMPLETO tipo="+e.getClass().getSimpleName());}
        finally {
            if(pendiente!=null && !pendiente.isDone())pendiente.cancel(true);
            getF6Evento("OBSERVADOR_FIN duracionNs="+(System.nanoTime()-inicio));
        }
    }
    private String getF6MuestraSql() throws Exception {
        assertTrue(sql.isRunning());assertTrue(database.matches("lionsun_f1_[0-9a-f]{32}"));
        var propiedades=new Properties();propiedades.setProperty("user",sql.getUsername());propiedades.setProperty("password",sql.getPassword());
        // Solo esta conexión diagnóstica independiente; no cambia Hikari, HTTP ni JDBC financieros.
        propiedades.setProperty("loginTimeout","1");propiedades.setProperty("socketTimeout","1000");
        propiedades.setProperty("cancelQueryTimeout","1");
        long inicio=System.nanoTime();
        try(var conn=new ContainerOnlyDriver().connect(capability,propiedades);var st=conn.createStatement()) {
            assertEquals(database,conn.getCatalog());assertTrue(conn.getAutoCommit());st.setQueryTimeout(1);
            var salida=new StringBuilder("SQL_CANDIDATOS sin_correlacion_directa_de_conexion ");int filas=0;
            // Una sentencia, TOP(2), solo peticiones activas de nuestra base que coincidan con F6-A.
            // No recorre sesiones ni locks ni planes. Se excluye la propia consulta del observador.
            try(var rs=st.executeQuery("""
                SELECT TOP(2) r.session_id,r.request_id,r.status,r.wait_type,r.wait_time,r.blocking_session_id,
                  r.cpu_time,r.total_elapsed_time,r.logical_reads,r.reads,r.writes,r.open_transaction_count,r.transaction_id
                FROM sys.dm_exec_requests r OUTER APPLY sys.dm_exec_sql_text(r.sql_handle) t
                WHERE r.database_id=DB_ID() AND r.session_id<>@@SPID
                  AND t.text LIKE '%WITH ajustes AS (%' AND t.text LIKE '%FROM entrega e CROSS JOIN movimientos m%'
                """)) {
                while(rs.next()) {filas++;for(int i=1;i<=rs.getMetaData().getColumnCount();i++)
                    salida.append(rs.getMetaData().getColumnLabel(i)).append('=').append(rs.getString(i)).append(' ');}
            }
            return salida.append("filas=").append(filas).append(" duracionNs=").append(System.nanoTime()-inicio)
                    .append(" repositoryEnCurso=").append(medicionGetF6.repositoryInicio!=0 && medicionGetF6.repositoryFin==0).toString();
        }
    }
    private void getF6Verificar(HttpResponse<String> respuesta,java.time.LocalDate p,java.time.LocalDate q) throws Exception {
        assertEquals(200,respuesta.statusCode());
        var r=json.readTree(respuesta.body());
        assertFalse(respuesta.body().contains("password"));assertFalse(respuesta.body().contains("recibo"));
        assertFalse(respuesta.body().contains("idempotencia"));getF6Evento("RESPUESTA_F6 "+respuesta.body());
        assertEquals(8,r.size());
        assertEquals(p.toString(),r.get("periodo").get("desde").asText());assertEquals(q.toString(),r.get("periodo").get("hasta").asText());
        assertEquals("America/Lima",r.get("zonaNegocio").asText());java.time.Instant.parse(r.get("consultadoEn").asText());
        var entrega=r.get("ventasPorEntrega");assertEquals(5,entrega.size());
        f6Monto("150.01",entrega,"importeInicial");f6Monto("0.00",entrega,"correccionesNetasAcumuladas");
        f6Monto("0.00",entrega,"anulacionesAcumuladas");f6Monto("150.01",entrega,"importeVigenteActual");assertEquals(2,entrega.get("cantidadGuiasEntregadas").asLong());
        var ventas=r.get("movimientosVentasPeriodo");assertEquals(5,ventas.size());
        f6Monto("150.01",ventas,"iniciales");f6Monto("0.00",ventas,"cargosCorreccion");f6Monto("0.00",ventas,"abonosCorreccion");
        f6Monto("0.00",ventas,"anulaciones");f6Monto("150.01",ventas,"neto");
        var cobros=r.get("cobranzasPeriodo");assertEquals(3,cobros.size());
        f6Monto("200.02",cobros,"bruto");f6Monto("0.00",cobros,"reversiones");f6Monto("200.02",cobros,"neto");
        var saldos=r.get("saldosActuales");assertEquals(4,saldos.size());
        f6Monto("50.00",saldos,"deudaTotal");f6Monto("100.01",saldos,"creditoDisponible");
        assertEquals(2,saldos.get("guiasNoAnuladas").asLong());assertEquals(1,saldos.get("clientesConDeuda").asLong());
        assertEquals(1,r.get("anulacionesPeriodo").size());assertEquals(0,r.get("anulacionesPeriodo").get("cantidad").asLong());
        getF6Evento("CIFRAS_EXACTAS_APROBADAS");
    }
    void resumenF6DiagnosticoUnGet() throws Exception {
        assertTrue(diagnosticoGetF6,"Activar explícitamente lionsun.f6.get.diagnostico");
        assertInstanceOf(RelojGetF6.class,context.getBean(java.time.Clock.class));
        var q=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima"));var p=q.minusMonths(1).withDayOfMonth(1);
        getF6Evento("ESCENARIO rango="+p+".."+q+" un_admin_un_cliente_dos_guias_un_pago");
        var repo=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.operaciones.repository.ResumenAdministrativoRepository.class);
        var servicio=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.operaciones.service.ResumenAdministrativoService.class);
        var medirRepo=new org.springframework.aop.support.DefaultPointcutAdvisor((org.aopalliance.intercept.MethodInterceptor)inv->{
            if(!inv.getMethod().getName().equals("consultar"))return inv.proceed();
            medicionGetF6.llamadas.incrementAndGet();medicionGetF6.hiloRepository=Thread.currentThread();
            medicionGetF6.repositoryInicio=System.nanoTime();
            try{return inv.proceed();}finally{medicionGetF6.repositoryFin=System.nanoTime();}
        });
        var medirServicio=new org.springframework.aop.support.DefaultPointcutAdvisor((org.aopalliance.intercept.MethodInterceptor)inv->{
            try{return inv.proceed();}finally{if(inv.getMethod().getName().equals("obtener"))medicionGetF6.servicioFin=System.nanoTime();}
        });
        var observador=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"f6-get-observador");t.setDaemon(true);return t;});
        var consulta=java.util.concurrent.Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"f6-get-dmv");t.setDaemon(true);return t;});
        java.util.concurrent.ScheduledFuture<?> muestra=null;
        repo.addAdvisor(0,medirRepo);servicio.addAdvisor(0,medirServicio);
        try {
            cierreF6Activo=true;
            getF6Preparar("administrador",()->{try(var etapa=etapaPrueba("JDBC:admin-diagnostico-F6")) {
                context.getBean(PrimerAdministradorService.class).crear("Administrador diagnóstico F6","admin.test",password);
                habilitarSnapshotEfimero();}return null;});
            getF6Preparar("primer-HTTP-20s",()->{getF6PrimerHttp();return null;});
            var cmds=new ArrayList<ComandoC5>();
            int c=getF6Preparar("cliente",()->json.readTree(c5Comando(cmds,"POST","/api/clientes","{\"nombre\":\"Diagnostico GET F6\"}","admin.test","f6-get-cliente",201).recibo()).get("cliente").get("id").asInt());
            String g1="{\"clienteId\":"+c+",\"numeroGuia\":\"960201\",\"fechaEntrega\":\""+p+"\",\"cantidadDocenas\":2,\"importeTotal\":100.01}";
            getF6Preparar("G1",()->c5Comando(cmds,"POST","/api/guias",g1,"admin.test","f6-get-g1",201));
            var pago=getF6Preparar("pago-original",()->c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"200.02").replace("2026-01-02",p.toString()),"admin.test","f6-get-pago",201));
            var rp=json.readTree(pago.recibo());assertEquals(p.toString(),rp.get("fechaPago").asText());
            cierreF6Fecha(rp,"fechaAplicacion",q);f6Monto("100.01",rp,"importeTotalAplicado");f6Monto("100.01",rp,"creditoGenerado");
            getF6Preparar("G2",()->c5Comando(cmds,"POST","/api/guias",g1.replace("960201","960202").replace("100.01","50.00"),"admin.test","f6-get-g2",201));
            guardaEsperas.exigirSinEsperas();assertEquals(q,java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")));
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+f6Ruta(p.toString(),q.toString())))
                    .header("Cookie",cookieSesion("admin.test",password)).GET().build();
            getF6Evento("HTTP_INICIO GET resumen rango="+p+".."+q);
            medicionGetF6.httpActivo=true;
            muestra=observador.schedule(()->getF6Observar(consulta),10,java.util.concurrent.TimeUnit.SECONDS);
            HttpResponse<String> respuesta;
            try(var etapa=etapaPrueba("HTTP:GET:F6-diagnostico-unico")) {
                try {medicionGetF6.httpInicio=System.nanoTime();respuesta=client.send(request,HttpResponse.BodyHandlers.ofString());}
                finally {medicionGetF6.httpFin=System.nanoTime();medicionGetF6.httpActivo=false;}
            }
            getF6Evento("HTTP_FIN status="+respuesta.statusCode()+" duracionNs="+(medicionGetF6.httpFin-medicionGetF6.httpInicio)
                    +" incidencia="+guardaEsperas.primeraIncidencia());
            // Se comprueban las cifras aunque el HTTP sea lento; la guarda sigue haciendo fallar la prueba.
            assertAll("Respuesta y validez independientes",
                    ()->getF6Verificar(respuesta,p,q),()->guardaEsperas.exigirSinEsperas(),
                    ()->assertEquals(1,medicionGetF6.llamadas.get()),
                    ()->assertTrue(medicionGetF6.validacionFin>=medicionGetF6.repositoryFin && medicionGetF6.repositoryFin>0),
                    ()->assertEquals(q,java.time.LocalDate.now(java.time.ZoneId.of("America/Lima"))));
        } finally {
            medicionGetF6.httpActivo=false;if(muestra!=null)muestra.cancel(false);
            cierreF6Activo=false;cierreF6CsrfInicial=null;cierreF6CookieInicial=null;
            repo.removeAdvisor(medirRepo);servicio.removeAdvisor(medirServicio);
            observador.shutdown();consulta.shutdown();
            boolean observadorCerrado=observador.awaitTermination(4,java.util.concurrent.TimeUnit.SECONDS);
            boolean consultaCerrada=consulta.awaitTermination(2,java.util.concurrent.TimeUnit.SECONDS);
            if(!observadorCerrado)observador.shutdownNow();if(!consultaCerrada)consulta.shutdownNow();
            var m=medicionGetF6;
            getF6Evento("MEDICIONES_NS httpInicio="+m.httpInicio+" httpFin="+m.httpFin+" repositoryInicio="+m.repositoryInicio
                    +" repositoryFin="+m.repositoryFin+" validacionFin="+m.validacionFin+" servicioFin="+m.servicioFin
                    +" repositoryDuracion="+(m.repositoryFin==0?"NO_DISPONIBLE":m.repositoryFin-m.repositoryInicio)
                    +" javaPosteriorDuracion="+(m.validacionFin==0?"NO_DISPONIBLE":m.validacionFin-m.repositoryFin));
            getF6Evento("LIMPIEZA observadorCerrado="+observadorCerrado+" consultaCerrada="+consultaCerrada
                    +" capturaRealizada="+m.captura.get()+" incidencia="+guardaEsperas.primeraIncidencia());
            assertTrue(observadorCerrado && consultaCerrada,"Diagnóstico no terminó dentro de su presupuesto de limpieza");
        }
    }
    private record ComandoC5(String metodo,String ruta,String body,String actor,String clave,String recibo,int status) {}
    private ComandoC5 c5Comando(List<ComandoC5> comandos,String metodo,String ruta,String body,String actor,String clave,int status) throws Exception {
        var respuesta=customer(metodo,ruta,body,actor,clave,true);assertEquals(status,respuesta.statusCode(),respuesta.body());
        var cmd=new ComandoC5(metodo,ruta,body,actor,clave,respuesta.body(),status);comandos.add(cmd);return cmd;
    }
    private tools.jackson.databind.JsonNode c5Get(String ruta) throws Exception {
        var r=get(ruta,"seller.test",password);assertEquals(200,r.statusCode(),r.body());return json.readTree(r.body());
    }
    private void c5Iniciar() throws Exception {
        creditoC4Bootstrap();
        if(scalar("SELECT snapshot_isolation_state FROM sys.databases WHERE name=DB_NAME()") == 0)habilitarSnapshotEfimero();
    }
    private int c5Cliente(List<ComandoC5> cmds,String clave) throws Exception {
        return json.readTree(c5Comando(cmds,"POST","/api/clientes","{\"nombre\":\""+clave+"\"}","seller.test",clave,201).recibo()).get("cliente").get("id").asInt();
    }
    private int c5Guia(List<ComandoC5> cmds,int c,String numero,String importe,String fecha) throws Exception {
        String body="{\"clienteId\":"+c+",\"numeroGuia\":\""+numero+"\",\"fechaEntrega\":\""+fecha+"\",\"cantidadDocenas\":2,\"importeTotal\":"+importe+"}";
        return json.readTree(c5Comando(cmds,"POST","/api/guias",body,"seller.test","c5-guia-"+numero,201).recibo()).get("guia").get("id").asInt();
    }
    private static java.math.BigDecimal c5Dinero(String n) {return com.lionsun.testsupport.ConciliacionFinanciera.dinero(n);}
    private void c5Importe(java.math.BigDecimal esperado,tools.jackson.databind.JsonNode real) {
        assertNotNull(real);assertEquals(0,esperado.compareTo(real.decimalValue()));
    }
    private com.lionsun.testsupport.ConciliacionFinanciera.Resultado c5Leer(int c) throws Exception {
        var ajustes=new ArrayList<com.lionsun.testsupport.ConciliacionFinanciera.Ajuste>();
        var pagos=new ArrayList<com.lionsun.testsupport.ConciliacionFinanciera.Pago>();
        var apps=new ArrayList<com.lionsun.testsupport.ConciliacionFinanciera.Aplicacion>();
        var comps=new ArrayList<com.lionsun.testsupport.ConciliacionFinanciera.Compensacion>();
        // Lecturas separadas, sin agregados monetarios ni JOIN aplicación/compensación.
        try(var conn=connection();var st=conn.createStatement()) {
            try(var etapa=etapaPrueba("JDBC:c5Leer:ajustes");var rs=st.executeQuery("SELECT j.id,j.venta_id,j.tipo,j.monto FROM dbo.ajuste j JOIN dbo.venta v ON v.id=j.venta_id WHERE v.cliente_id="+c)) {
                while(rs.next())ajustes.add(new com.lionsun.testsupport.ConciliacionFinanciera.Ajuste(rs.getInt(1),rs.getInt(2),rs.getString(3),rs.getBigDecimal(4)));
            }
            try(var etapa=etapaPrueba("JDBC:c5Leer:pagos");var rs=st.executeQuery("SELECT p.id,p.monto,CASE WHEN r.id IS NULL THEN 0 ELSE 1 END FROM dbo.pago p JOIN dbo.cobranza co ON co.id=p.cobranza_id LEFT JOIN dbo.reversion_pago r ON r.pago_id=p.id WHERE co.cliente_id="+c)) {
                while(rs.next())pagos.add(new com.lionsun.testsupport.ConciliacionFinanciera.Pago(rs.getInt(1),rs.getBigDecimal(2),rs.getBoolean(3)));
            }
            try(var etapa=etapaPrueba("JDBC:c5Leer:aplicaciones");var rs=st.executeQuery("SELECT a.id,a.pago_id,a.venta_id,a.operacion_id,a.secuencia,a.monto_aplicado FROM dbo.aplicacion_pago a JOIN dbo.pago p ON p.id=a.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id="+c)) {
                while(rs.next())apps.add(new com.lionsun.testsupport.ConciliacionFinanciera.Aplicacion(rs.getInt(1),rs.getInt(2),rs.getInt(3),rs.getInt(4),rs.getInt(5),rs.getBigDecimal(6)));
            }
            try(var etapa=etapaPrueba("JDBC:c5Leer:compensaciones");var rs=st.executeQuery("SELECT x.id,x.aplicacion_id,x.monto FROM dbo.compensacion_aplicacion x JOIN dbo.aplicacion_pago a ON a.id=x.aplicacion_id JOIN dbo.pago p ON p.id=a.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id="+c)) {
                while(rs.next())comps.add(new com.lionsun.testsupport.ConciliacionFinanciera.Compensacion(rs.getInt(1),rs.getInt(2),rs.getBigDecimal(3)));
            }
        }
        var anuladas=new HashSet<Integer>();
        try(var etapa=etapaPrueba("JDBC:c5Leer:anuladas");var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT id FROM dbo.venta WHERE cliente_id="+c+" AND operacion_anulacion_id IS NOT NULL")){while(rs.next())anuladas.add(rs.getInt(1));}
        var r=com.lionsun.testsupport.ConciliacionFinanciera.calcular(ajustes,pagos,apps,comps,anuladas);
        assertEquals(scalar("SELECT COUNT(*) FROM dbo.venta WHERE cliente_id="+c),r.guias().size());return r;
    }
    private com.lionsun.testsupport.ConciliacionFinanciera.Resultado c5Conciliar(int c,String deuda,String credito,String bruto,String revertido,int cantidadPagos) throws Exception {
        var r=c5Leer(c);com.lionsun.testsupport.ConciliacionFinanciera.comprobar(r,deuda,credito);
        assertEquals(c5Dinero(bruto),r.originales());assertEquals(c5Dinero(revertido),r.revertidos());assertEquals(cantidadPagos,r.pagos().size());
        assertEquals(cantidadPagos,scalar("SELECT COUNT(*) FROM dbo.cobranza WHERE cliente_id="+c));
        for(var e:r.guias().entrySet()) {
            var guia=c5Get("/api/guias/"+e.getKey());c5Importe(e.getValue().inicial(),guia.get("importeInicial"));
            c5Importe(e.getValue().vigente(),guia.get("importeVigente"));c5Importe(e.getValue().saldo(),guia.get("saldoPendiente"));
        }
        var cuenta=c5Get("/api/clientes/"+c+"/estado-cuenta");
        c5Importe(r.deuda(),cuenta.get("deudaPendienteTotal"));c5Importe(r.credito(),cuenta.get("creditoDisponible"));
        c5Importe(r.obligaciones(),cuenta.get("importeVigenteTotal"));c5Importe(r.aplicado(),cuenta.get("totalAplicado"));
        assertEquals(r.guias().values().stream().filter(g->g.saldo().signum()>0).count(),cuenta.get("cantidadGuiasPendientes").asLong());
        var fuentes=c5Get("/api/clientes/"+c+"/credito?size=100");c5Importe(r.credito(),fuentes.get("creditoDisponibleTotal"));
        var vistos=new HashSet<Integer>();
        for(var p:fuentes.get("content")) {
            int id=p.get("pagoId").asInt();assertTrue(vistos.add(id));var esperado=r.pagos().get(id);assertNotNull(esperado);
            c5Importe(esperado.original(),p.get("montoOriginal"));c5Importe(esperado.aplicado(),p.get("aplicadoNeto"));c5Importe(esperado.disponible(),p.get("disponible"));
        }
        assertEquals(r.pagos().entrySet().stream().filter(e->e.getValue().disponible().signum()>0).map(Map.Entry::getKey).collect(java.util.stream.Collectors.toSet()),vistos);
        var deudores=c5Get("/api/clientes/deudores?size=100");boolean aparece=false;
        for(var d:deudores.get("content"))if(d.get("clienteId").asInt()==c) {assertFalse(aparece);aparece=true;c5Importe(r.deuda(),d.get("deudaPendienteTotal"));}
        assertEquals(r.deuda().signum()>0,aparece);
        var historial=c5Get("/api/clientes/"+c+"/cobranzas?size=100");assertFalse(historial.get("hasNext").asBoolean());
        assertEquals(cantidadPagos,historial.get("content").size());var netos=new HashMap<Integer,java.math.BigDecimal>();
        for(var h:historial.get("content")) {
            assertEquals(h,c5Get("/api/cobranzas/"+h.get("cobranzaId").asInt()));
            var p=h.get("pago");int id=p.get("pagoId").asInt();
            var esperado=r.pagos().get(id);assertNotNull(esperado);
            java.math.BigDecimal neto=c5Dinero("0");
            for(var a:p.get("aplicaciones")) {
                java.math.BigDecimal compensado=c5Dinero("0");
                for(var x:a.get("compensaciones"))compensado=compensado.add(x.get("importe").decimalValue());
                var valor=a.get("importeAplicado").decimalValue().subtract(compensado);
                c5Importe(valor,a.get("importeNeto"));neto=neto.add(valor);
                assertEquals(a.get("operacionId").asInt()==h.get("operacionId").asInt()?"INICIAL":"POSTERIOR",a.get("origen").asText());
            }
            assertNull(netos.put(id,neto));assertEquals(0,esperado.aplicado().compareTo(neto));
            assertEquals(esperado.vigente().signum()==0?"REVERTIDO":"VIGENTE",p.get("estado").asText());
        }
        var eventos=new HashSet<String>();int offset=0;boolean mas;
        do {
            var pagina=c5Get("/api/clientes/"+c+"/credito/movimientos?page="+offset+"&size=3");
            for(var e:pagina.get("content")) {
                String tipo=e.get("tipo").asText();int id=e.get("referenciaId").asInt();assertTrue(eventos.add(tipo+":"+id));
                String tabla=switch(tipo){case "INGRESO_PAGO"->"pago";case "APLICACION_PAGO"->"aplicacion_pago";case "COMPENSACION_APLICACION"->"compensacion_aplicacion";case "REVERSION_PAGO"->"reversion_pago";default->throw new AssertionError("Evento desconocido");};
                assertEquals(1,scalar("SELECT COUNT(*) FROM dbo."+tabla+" WHERE id="+id));
                assertTrue(e.get("importe").decimalValue().signum()>0);assertTrue(r.pagos().containsKey(e.get("pagoId").asInt()));
                String importe=switch(tipo){case "APLICACION_PAGO"->"SELECT monto_aplicado FROM dbo.aplicacion_pago WHERE id="+id;case "REVERSION_PAGO"->"SELECT p.monto FROM dbo.reversion_pago x JOIN dbo.pago p ON p.id=x.pago_id WHERE x.id="+id;default->"SELECT monto FROM dbo."+tabla+" WHERE id="+id;};
                try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery(importe)){assertTrue(rs.next());c5Importe(rs.getBigDecimal(1),e.get("importe"));assertFalse(rs.next());}
                try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT actor_id,tipo,registrado_en FROM dbo.operacion WHERE id="+e.get("operacionId").asInt())) {
                    assertTrue(rs.next());assertEquals(rs.getInt(1),e.get("actorId").asInt());assertEquals(rs.getString(2),e.get("tipoOperacion").asText());
                    assertEquals(rs.getTimestamp(3).toLocalDateTime().toInstant(java.time.ZoneOffset.UTC),java.time.Instant.parse(e.get("registradoEn").asText()));
                }
            }
            mas=pagina.get("hasNext").asBoolean();offset++;
        } while(mas);
        int esperados=cantidadPagos+scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago a JOIN dbo.pago p ON p.id=a.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id="+c)
          +scalar("SELECT COUNT(*) FROM dbo.compensacion_aplicacion x JOIN dbo.aplicacion_pago a ON a.id=x.aplicacion_id JOIN dbo.pago p ON p.id=a.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id="+c)
          +scalar("SELECT COUNT(*) FROM dbo.reversion_pago x JOIN dbo.pago p ON p.id=x.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id="+c);
        assertEquals(esperados,eventos.size());return r;
    }
    private void c5Trazas(List<ComandoC5> cmds) throws Exception {
        for(var cmd:cmds) {
            int op=json.readTree(cmd.recibo()).get("operacionId").asInt();
            try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT actor_id,clave_idempotencia,recibo_json FROM dbo.operacion WHERE id="+op)) {
                assertTrue(rs.next());assertEquals(users().findByUsername(cmd.actor()).orElseThrow().getId().intValue(),rs.getInt(1));
                assertEquals(cmd.clave(),rs.getString(2));assertEquals(cmd.recibo(),rs.getString(3));assertFalse(rs.next());
            }
            assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE operacion_id="+op));
        }
    }
    private List<String> c5Snapshot(int c) throws Exception {
        try(var etapa=etapaPrueba("JDBC:c5Snapshot:completo")) {
        var filas=new ArrayList<String>();
        try(var conn=connection();var st=conn.createStatement()) {
            for(String tabla:List.of("operacion","cobranza","pago","ajuste","aplicacion_pago","compensacion_aplicacion","reversion_pago","historial_cambio"))
                try(var rs=st.executeQuery("SELECT COUNT(*) FROM dbo."+tabla)){assertTrue(rs.next());filas.add(tabla+":"+rs.getInt(1));}
            for(String tabla:List.of("cobranza","pago","ajuste","aplicacion_pago","compensacion_aplicacion","reversion_pago","historial_cambio"))
                try(var rs=st.executeQuery("SELECT * FROM dbo."+tabla+" ORDER BY id")) {
                    int columnas=rs.getMetaData().getColumnCount();
                    while(rs.next()){var fila=new StringBuilder(tabla);for(int i=1;i<=columnas;i++)fila.append('|').append(rs.getString(i));filas.add(fila.toString());}
                }
            try(var rs=st.executeQuery("SELECT id,version FROM dbo.venta WHERE cliente_id="+c+" ORDER BY id")){while(rs.next())filas.add("guia:"+rs.getInt(1)+":"+rs.getLong(2));}
            try(var rs=st.executeQuery("SELECT version FROM dbo.cliente WHERE id="+c)){assertTrue(rs.next());filas.add("cliente:"+rs.getLong(1));}
        }
        filas.add(c5Leer(c).toString());return List.copyOf(filas);
        }
    }
    private void c5Replays(int c,List<ComandoC5> cmds,List<ComandoC5> repetir) throws Exception {
        var antes=c5Snapshot(c);
        for(var cmd:repetir) {
            var r=customer(cmd.metodo(),cmd.ruta(),cmd.body(),cmd.actor(),cmd.clave(),true);
            assertEquals(cmd.status(),r.statusCode());assertEquals(cmd.recibo(),r.body());assertEquals(antes,c5Snapshot(c));
        }
        c5Trazas(cmds);creditoC4Pool();
    }
    @Test @Order(79) void movimientosCreditoC5PreservanInstanteUtc() throws Exception {
        assertEquals(java.time.ZoneId.of("America/Lima"), java.time.ZoneId.systemDefault(),
                "Ejecutar esta regresion con -Duser.timezone=America/Lima");
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"c5-temporal");
        var cmd=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"10.01"),"seller.test","c5-temporal-pago",201);
        var recibo=json.readTree(cmd.recibo());int op=recibo.get("operacionId").asInt();
        var instante=java.time.Instant.parse(recibo.get("registradoEn").asText());
        assertEquals(0,instante.getNano()%1000,"Precision de microsegundos");
        try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery(
                "SELECT registrado_en FROM dbo.operacion WHERE id="+op)) {
            assertTrue(rs.next());
            assertEquals(instante,rs.getTimestamp(1,Calendar.getInstance(TimeZone.getTimeZone("UTC"))).toInstant());
            assertEquals(instante,rs.getObject(1,java.time.LocalDateTime.class).toInstant(java.time.ZoneOffset.UTC));
            // Dos contextos de lectura explicitos, sin cambiar la zona global JVM.
            assertEquals(instante,rs.getTimestamp(1,Calendar.getInstance(TimeZone.getTimeZone("America/Lima")))
                    .toLocalDateTime().toInstant(java.time.ZoneOffset.UTC));
        }
        var movimientos=c5Get("/api/clientes/"+c+"/credito/movimientos").get("content");
        assertEquals(1,movimientos.size());var movimiento=movimientos.get(0);
        assertEquals(op,movimiento.get("operacionId").asInt());
        assertEquals(instante,java.time.Instant.parse(movimiento.get("registradoEn").asText()));
        assertEquals(recibo.get("fechaPago").asText(),movimiento.get("fechaEfectiva").asText());
    }
    @Test @Order(80) void conciliacionC5CicloCompleto() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"c5-principal");
        int g1=c5Guia(cmds,c,"930001","100.01","2026-01-01"),g2=c5Guia(cmds,c,"930002","50.00","2026-01-02");
        c5Conciliar(c,"150.01","0","0","0",0);
        var p1=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g1,"40.00"),"seller.test","c5-p1",201);
        c5Conciliar(c,"110.01","0","40","0",1);
        var p2=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g1,"200.02"),"seller.test","c5-p2",201);
        int fuente=json.readTree(p2.recibo()).get("pagoId").asInt();c5Conciliar(c,"0","90.01","240.02","0",2);
        int g3=c5Guia(cmds,c,"930003","120.00","2026-01-03");c5Conciliar(c,"120","90.01","240.02","0",2);
        var a=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g3,"30.00"),"seller.test","c5-c4-a",201);
        c5Conciliar(c,"90","60.01","240.02","0",2);
        var b=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g3,"20.01"),"admin.test","c5-c4-b",201);
        c5Conciliar(c,"69.99","40","240.02","0",2);
        for(var cmd:List.of(a,b))assertEquals(fuente,json.readTree(cmd.recibo()).get("aplicaciones").get(0).get("pagoId").asInt());
        var p3=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g3,"10.00").replace("2026-01-02","2026-01-04"),"admin.test","c5-p3",201);
        c5Conciliar(c,"59.99","40","250.02","0",3);
        int ultimo=json.readTree(p3.recibo()).get("pagoId").asInt();
        assertEquals(ultimo,c5Get("/api/clientes/"+c+"/estado-cuenta").get("ultimoPago").get("pagoId").asInt());
        var rev=c5Comando(cmds,"POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","c5-rev",201);
        var rr=json.readTree(rev.recibo());assertEquals(4,rr.get("aplicaciones").size());
        var compensaciones=new ArrayList<java.math.BigDecimal>();
        for(var x:rr.get("aplicaciones"))compensaciones.add(x.get("montoCompensado").decimalValue());
        assertEquals(0,c5Dinero("160.02").compareTo(compensaciones.stream().reduce(c5Dinero("0"),java.math.BigDecimal::add)));
        c5Importe(c5Dinero("200.02"),rr.get("montoRevertido"));
        var finalizado=c5Conciliar(c,"220.01","0","250.02","200.02",3);
        assertEquals(c5Dinero("60.01"),finalizado.guias().get(g1).saldo());assertEquals(c5Dinero("50"),finalizado.guias().get(g2).saldo());assertEquals(c5Dinero("110"),finalizado.guias().get(g3).saldo());
        assertEquals(c5Dinero("50"),finalizado.aplicado());assertEquals(c5Dinero("0"),finalizado.pagos().get(fuente).aplicado());
        assertEquals(ultimo,c5Get("/api/clientes/"+c+"/estado-cuenta").get("ultimoPago").get("pagoId").asInt());
        c5Replays(c,cmds,List.of(p1,p2,p3,a,b,rev));
        Files.writeString(Path.of("target/c5-principal-resumen.txt"),finalizado.toString());
    }
    @Test @Order(81) void conciliacionC5VariasFuentes() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"c5-fuentes");
        var a=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"100").replace("2026-01-02","2026-01-01"),"seller.test","c5-fuente-a",201);
        var b=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"150"),"seller.test","c5-fuente-b",201);
        int pa=json.readTree(a.recibo()).get("pagoId").asInt(),pb=json.readTree(b.recibo()).get("pagoId").asInt();
        int g=c5Guia(cmds,c,"930010","200","2026-01-01");c5Conciliar(c,"200","250","250","0",2);
        var uso=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"180"),"seller.test","c5-dos-fuentes",201);
        var detalle=json.readTree(uso.recibo()).get("aplicaciones");assertEquals(2,detalle.size());
        assertEquals(pa,detalle.get(0).get("pagoId").asInt());assertEquals(pb,detalle.get(1).get("pagoId").asInt());
        c5Importe(c5Dinero("100"),detalle.get(0).get("importeAplicado"));c5Importe(c5Dinero("80"),detalle.get(1).get("importeAplicado"));
        c5Conciliar(c,"20","70","250","0",2);
        var rev=c5Comando(cmds,"POST",rutaReversion(pa),MOTIVO_REV,"admin.test","c5-fuente-rev",201);
        assertEquals(1,json.readTree(rev.recibo()).get("aplicaciones").size());
        var r=c5Conciliar(c,"120","70","250","100",2);
        assertEquals(c5Dinero("80"),r.pagos().get(pb).aplicado());assertEquals(c5Dinero("70"),r.pagos().get(pb).disponible());
        assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.compensacion_aplicacion x JOIN dbo.aplicacion_pago a ON a.id=x.aplicacion_id WHERE a.pago_id="+pb));
        c5Replays(c,cmds,List.of(a,b,uso,rev));
    }
    @Test @Order(82) void conciliacionC5Inactivo() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"c5-inactivo");
        int g1=c5Guia(cmds,c,"930020","100","2026-01-01");
        var pago=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g1,"180"),"seller.test","c5-inactivo-pago",201);
        c5Conciliar(c,"0","80","180","0",1);
        int g2=c5Guia(cmds,c,"930021","120","2026-01-01");c5Conciliar(c,"120","80","180","0",1);
        long version=c5Get("/api/clientes/"+c).get("version").asLong();
        c5Comando(cmds,"PATCH","/api/clientes/"+c+"/estado","{\"version\":"+version+",\"activo\":false,\"motivo\":\"Baja administrativa\"}","admin.test","c5-inactivo-baja",200);
        var a=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g2,"30"),"seller.test","c5-inactivo-c4-a",201);
        c5Conciliar(c,"90","50","180","0",1);
        var b=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g2,"20"),"admin.test","c5-inactivo-c4-b",201);
        c5Conciliar(c,"70","30","180","0",1);
        var antes=c5Snapshot(c);
        assertEquals(409,customer("POST","/api/guias","{\"clienteId\":"+c+",\"numeroGuia\":\"930022\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":100}","admin.test","c5-inactivo-no-guia",true).statusCode());
        assertEquals(antes,c5Snapshot(c));assertFalse(c5Get("/api/clientes/"+c).get("activo").asBoolean());
        c5Replays(c,cmds,List.of(pago,a,b));
    }
    @Test @Order(83) void conciliacionC5AjustesPrevios() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"c5-ajustes");
        int g=c5Guia(cmds,c,"930030","100","2026-01-01");
        var cargo=c5Comando(cmds,"PATCH","/api/guias/"+g+"/importe",importeRequest(0,"110"),"seller.test","c5-cargo",200);
        c5Conciliar(c,"110","0","0","0",0);
        long version=c5Get("/api/guias/"+g).get("version").asLong();
        var abono=c5Comando(cmds,"PATCH","/api/guias/"+g+"/importe",importeRequest(version,"105"),"seller.test","c5-abono",200);
        var r=c5Conciliar(c,"105","0","0","0",0);
        assertEquals(c5Dinero("100"),r.guias().get(g).inicial());assertEquals(c5Dinero("105"),r.guias().get(g).vigente());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+g+" AND tipo='CORRECCION_CARGO' AND monto=10"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+g+" AND tipo='CORRECCION_ABONO' AND monto=5"));
        var pago=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40"),"seller.test","c5-ajuste-pago",201);
        c5Conciliar(c,"65","0","40","0",1);c5Replays(c,cmds,List.of(cargo,abono,pago));
    }
    @Test @Order(84) void conciliacionC5CarreraMultiguia() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"c5-carrera");
        var ingreso=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"200"),"seller.test","c5-carrera-ingreso",201);
        int p=json.readTree(ingreso.recibo()).get("pagoId").asInt();
        int g1=c5Guia(cmds,c,"930040","100","2026-01-01"),g2=c5Guia(cmds,c,"930041","100","2026-01-02"),g3=c5Guia(cmds,c,"930042","100","2026-01-03");
        c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g1,"40"),"seller.test","c5-carrera-uso-a",201);
        c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g2,"30"),"admin.test","c5-carrera-uso-b",201);
        c5Conciliar(c,"230","130","200","0",1);
        var rev=customerRequest("POST",rutaReversion(p),MOTIVO_REV,"admin.test","c5-carrera-rev",true);
        var uso=customerRequest("POST",creditoC4Ruta(c),creditoC4Body(g3,"50"),"seller.test","c5-carrera-nuevo",true);
        var r=creditoC4Competir(rev,uso,context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class),context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class));
        Files.writeString(Path.of("target/c5-carrera.txt"),"reversion="+r.get(0).statusCode()+"\nconsumo="+r.get(1).statusCode());
        assertEquals(201,r.get(0).statusCode(),r.get(0).body());assertTrue(List.of(201,409).contains(r.get(1).statusCode()),r.get(1).body());
        var comandoRev=new ComandoC5("POST",rutaReversion(p),MOTIVO_REV,"admin.test","c5-carrera-rev",r.get(0).body(),201);cmds.add(comandoRev);
        var replays=new ArrayList<ComandoC5>();replays.add(comandoRev);
        if(r.get(1).statusCode()==201) {
            var comandoUso=new ComandoC5("POST",creditoC4Ruta(c),creditoC4Body(g3,"50"),"seller.test","c5-carrera-nuevo",r.get(1).body(),201);cmds.add(comandoUso);replays.add(comandoUso);
        } else assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='c5-carrera-nuevo'"));
        var fin=c5Conciliar(c,"300","0","200","200",1);
        assertEquals(c5Dinero("0"),fin.pagos().get(p).aplicado());
        assertEquals(r.get(1).statusCode()==201?3:2,json.readTree(r.get(0).body()).get("aplicaciones").size());
        c5Replays(c,cmds,replays);
    }
    private ComandoC5 corregirConPagos(List<ComandoC5> cmds,int g,String monto,String key) throws Exception {
        long version=c5Get("/api/guias/"+g).get("version").asLong();
        return c5Comando(cmds,"PATCH","/api/guias/"+g+"/importe",importeRequest(version,monto),"admin.test",key,200);
    }
    @Test @Order(85) void correccionConPagosCicloFinanciero() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"cor-pagos");
        var origen=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"300"),"seller.test","cor-origen",201);
        int fuente=json.readTree(origen.recibo()).get("pagoId").asInt();
        int g=c5Guia(cmds,c,"940001","100","2026-01-01"),otro=c5Guia(cmds,c,"940002","100","2026-01-01");
        var inicial=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"10"),"seller.test","cor-inicial",201);
        var a=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"40"),"seller.test","cor-a",201);
        var b=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"30"),"admin.test","cor-b",201);
        c5Conciliar(c,"120","230","310","0",2);
        var aumento=corregirConPagos(cmds,g,"120","cor-aumento");c5Conciliar(c,"140","230","310","0",2);
        var sinExceso=corregirConPagos(cmds,g,"100","cor-sin-exceso");c5Conciliar(c,"120","230","310","0",2);
        var reduccion=corregirConPagos(cmds,g,"50","cor-reducir");var recibo=json.readTree(reduccion.recibo());
        assertEquals(2,recibo.get("version").asInt());assertEquals(1,recibo.get("compensaciones").size());
        assertEquals(json.readTree(b.recibo()).get("aplicaciones").get(0).get("aplicacionId"),recibo.get("compensaciones").get(0).get("aplicacionId"));
        assertEquals(fuente,recibo.get("compensaciones").get(0).get("pagoId").asInt());
        c5Importe(c5Dinero("30"),recibo.get("creditoLiberado"));c5Conciliar(c,"100","260","310","0",2);
        var parcial=corregirConPagos(cmds,g,"40","cor-parcial");c5Conciliar(c,"100","270","310","0",2);
        var rp=json.readTree(parcial.recibo());assertEquals(1,rp.get("compensaciones").size());c5Importe(c5Dinero("10"),rp.get("creditoLiberado"));
        assertEquals(json.readTree(a.recibo()).get("aplicaciones").get(0).get("aplicacionId"),rp.get("compensaciones").get(0).get("aplicacionId"));
        long version=c5Get("/api/guias/"+g).get("version").asLong();var antes=c5Snapshot(c);
        assertEquals(409,customer("PATCH","/api/guias/"+g+"/importe",importeRequest(version,"60"),"seller.test","cor-no-vendedor",true).statusCode());
        assertEquals(409,customer("PATCH","/api/guias/"+g+"/importe",importeRequest(version,"60"),"admin.test","cor-parcial",true).statusCode());
        assertEquals(antes,c5Snapshot(c));
        var uso=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(otro,"20"),"seller.test","cor-reusar",201);
        c5Conciliar(c,"80","250","310","0",2);
        var rev=c5Comando(cmds,"POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","cor-revertir",201);
        c5Conciliar(c,"130","0","310","300",2);
        c5Replays(c,cmds,List.of(origen,inicial,a,b,aumento,sinExceso,reduccion,parcial,uso,rev));
    }
    @Test @Order(86) void correccionConPagosRollback() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"cor-rollback");
        int g=c5Guia(cmds,c,"940010","100","2026-01-01");
        c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"100"),"seller.test","cor-rollback-pago",201);
        long version=c5Get("/api/guias/"+g).get("version").asLong();String ruta="/api/guias/"+g+"/importe",body=importeRequest(version,"80");
        for(String tabla:List.of("compensacion_aplicacion","historial_cambio","operacion")) {
            var antes=c5Snapshot(c);
            String check=tabla.equals("operacion")?"tipo<>'CORREGIR_IMPORTE_GUIA' OR recibo_json='{}'":tabla.equals("historial_cambio")?"venta_id IS NULL OR venta_id<>"+g:"monto<>20";
            ejecutarSql("ALTER TABLE dbo."+tabla+" WITH NOCHECK ADD CONSTRAINT ck_cor_fallo CHECK("+check+")");
            try {assertEquals(500,customer("PATCH",ruta,body,"admin.test","cor-rollback",true).statusCode());assertEquals(antes,c5Snapshot(c));}
            finally {ejecutarSql("ALTER TABLE dbo."+tabla+" DROP CONSTRAINT ck_cor_fallo");}
        }
        var ok=c5Comando(cmds,"PATCH",ruta,body,"admin.test","cor-rollback",200);c5Conciliar(c,"0","20","100","0",1);
        int p=c5Leer(c).pagos().keySet().iterator().next();
        var rev=c5Comando(cmds,"POST",rutaReversion(p),MOTIVO_REV,"admin.test","cor-rollback-rev",201);c5Conciliar(c,"80","0","100","100",1);
        long actual=c5Get("/api/guias/"+g).get("version").asLong();var antes=c5Snapshot(c);
        assertEquals(409,customer("PATCH",ruta,importeRequest(actual,"90"),"seller.test","cor-historico-cero",true).statusCode());assertEquals(antes,c5Snapshot(c));
        var administrativo=corregirConPagos(cmds,g,"90","cor-historico-admin");c5Conciliar(c,"90","0","100","100",1);
        assertEquals(0,json.readTree(administrativo.recibo()).get("compensaciones").size());
        c5Replays(c,cmds,List.of(ok,rev,administrativo));
    }
    @Test @Order(87) void correccionConPagosCarreras() throws Exception {
        c5Iniciar();
        for(int modo=0;modo<4;modo++) {
            var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"cor-carrera-"+modo);
            var ingreso=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"150"),"seller.test","cor-race-ingreso-"+modo,201);
            int pago=json.readTree(ingreso.recibo()).get("pagoId").asInt();int g=c5Guia(cmds,c,"94002"+modo,"100","2026-01-01");
            c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"60"),"seller.test","cor-race-inicial-"+modo,201);
            long version=c5Get("/api/guias/"+g).get("version").asLong();String ruta="/api/guias/"+g+"/importe",body=importeRequest(version,"50");
            String metodoB=modo==3?"PATCH":"POST",rutaB=modo==0?"/api/cobranzas":modo==1?creditoC4Ruta(c):modo==2?rutaReversion(pago):ruta;
            String bodyB=modo==0?cobro(c,g,"20"):modo==1?creditoC4Body(g,"20"):modo==2?MOTIVO_REV:importeRequest(version,"70");
            String claveA="cor-race-a-"+modo,claveB="cor-race-b-"+modo;
            var a=customerRequest("PATCH",ruta,body,"admin.test",claveA,true);var b=customerRequest(metodoB,rutaB,bodyB,"admin.test",claveB,true);
            Object otro=modo==0?context.getBean(com.lionsun.cobranzas.service.PagoService.class):modo==1?context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class):modo==2?context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class):context.getBean(com.lionsun.guias.service.GuiaService.class);
            var respuestas=creditoC4Competir(a,b,context.getBean(com.lionsun.guias.service.GuiaService.class),otro);
            Files.writeString(Path.of("target/cor-carrera-"+modo+".txt"),"correccion="+respuestas.get(0).statusCode()+"\notra="+respuestas.get(1).statusCode());
            int sa=respuestas.get(0).statusCode(),sb=respuestas.get(1).statusCode();assertTrue(List.of(200,409).contains(sa));
            assertTrue(List.of(modo==3?200:201,409).contains(sb));
            if(modo==0){assertEquals(201,sb);c5Conciliar(c,sa==200?"0":"20",sa==200?"120":"90","170","0",2);}
            if(modo==1){assertTrue(sa==200?sb==409:sb==201);c5Conciliar(c,sa==200?"0":"20",sa==200?"100":"70","150","0",1);}
            if(modo==2){assertEquals(201,sb);c5Conciliar(c,sa==200?"50":"100","0","150","150",1);}
            if(modo==3){assertTrue(sa==200?sb==409:sb==200);c5Conciliar(c,sb==200?"10":"0",sb==200?"90":"100","150","0",1);}
            var repetir=new ArrayList<ComandoC5>();
            for(int i=0;i<2;i++) {
                int s=respuestas.get(i).statusCode();String clave=i==0?claveA:claveB;
                if(s==409){assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='"+clave+"'"));continue;}
                var cmd=new ComandoC5(i==0?"PATCH":metodoB,i==0?ruta:rutaB,i==0?body:bodyB,"admin.test",clave,respuestas.get(i).body(),s);cmds.add(cmd);repetir.add(cmd);
            }
            c5Replays(c,cmds,repetir);
        }
    }
    @Test @Order(88) void correccionConPagosMultiplesFuentes() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"cor-multiples");
        int g=c5Guia(cmds,c,"940030","100","2026-01-01");
        var p1=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40"),"seller.test","cor-multiple-p1",201);
        var p2=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"60").replace("2026-01-02","2026-01-01"),"seller.test","cor-multiple-p2",201);
        int a=json.readTree(p1.recibo()).get("pagoId").asInt(),b=json.readTree(p2.recibo()).get("pagoId").asInt();
        var cor=corregirConPagos(cmds,g,"20","cor-multiple");var detalle=json.readTree(cor.recibo()).get("compensaciones");
        assertEquals(2,detalle.size());assertEquals(b,detalle.get(0).get("pagoId").asInt());assertEquals(a,detalle.get(1).get("pagoId").asInt());
        c5Importe(c5Dinero("60"),detalle.get(0).get("monto"));c5Importe(c5Dinero("20"),detalle.get(1).get("monto"));
        var r=c5Conciliar(c,"0","80","100","0",2);
        assertEquals(c5Dinero("20"),r.pagos().get(a).disponible());assertEquals(c5Dinero("60"),r.pagos().get(b).disponible());
        var rev=c5Comando(cmds,"POST",rutaReversion(a),MOTIVO_REV,"admin.test","cor-multiple-rev",201);
        c5Conciliar(c,"20","60","100","40",2);c5Replays(c,cmds,List.of(p1,p2,cor,rev));
    }
    private String anulacionRuta(int g){return "/api/admin/guias/"+g+"/anulacion";}
    @Test @Order(87) void anulacionHistorialInmutable() throws Exception {
        creditoC4Bootstrap();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-get-historial");
        int g=c5Guia(cmds,c,"950095","100","2026-01-01");
        var p=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40"),"seller.test","anu-get-pago",201);
        int pago=json.readTree(p.recibo()).get("pagoId").asInt();
        c5Comando(cmds,"POST",anulacionRuta(g),anulacionBody(g),"admin.test","anu-get-anular",201);
        var antes=c5Snapshot(c);guardaEsperas.exigirSinEsperas();
        {
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/clientes/"+c+"/cobranzas?size=100"))
                .header("Cookie",cookieSesion("seller.test",password)).GET().build();
            HttpResponse<String> respuesta;

            try(var etapa=etapaPrueba("HTTP:historial")) {respuesta=client.send(request,HttpResponse.BodyHandlers.ofString());}
            guardaEsperas.exigirSinEsperas();assertEquals(200,respuesta.statusCode());
            var filas=json.readTree(respuesta.body()).get("content");assertEquals(1,filas.size());
            var fuente=filas.get(0).get("pago");assertEquals(pago,fuente.get("pagoId").asInt());
            assertEquals("VIGENTE",fuente.get("estado").asText());assertEquals(1,fuente.get("aplicaciones").size());
            var app=fuente.get("aplicaciones").get(0);c5Importe(c5Dinero("0"),app.get("importeNeto"));
            assertEquals(1,app.get("compensaciones").size());
        }
        assertEquals(antes,c5Snapshot(c));var r=c5Leer(c);
        com.lionsun.testsupport.ConciliacionFinanciera.comprobar(r,"0","40");
        guardaEsperas.exigirSinEsperas();creditoC4Pool();

    }
    @Test @Order(94) void anulacionReversionPosteriorYReplay() throws Exception {
        c5Iniciar();
        {

            var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-final-c2");
            var ingreso=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"150"),"seller.test","anu-final-fuente",201);
            int pago=json.readTree(ingreso.recibo()).get("pagoId").asInt();
            int g=c5Guia(cmds,c,"950080","100","2026-01-01"),otra=c5Guia(cmds,c,"950081","100","2026-01-01");
            c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"60"),"seller.test","anu-final-uso1",201);
            c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(otra,"30"),"seller.test","anu-final-uso2",201);
            var cierre=c5Comando(cmds,"POST",anulacionRuta(g),anulacionBody(g),"admin.test","anu-final-anular",201);
            c5Conciliar(c,"70","120","150","0",1);
            var rev=c5Comando(cmds,"POST",rutaReversion(pago),MOTIVO_REV,"admin.test","anu-final-revertir",201);
            assertEquals(1,json.readTree(rev.recibo()).get("aplicaciones").size());
            var r=c5Conciliar(c,"100","0","150","150",1);
            assertEquals(c5Dinero("0"),r.guias().get(g).saldo());assertEquals(c5Dinero("0"),r.guias().get(g).vigente());
            c5Replays(c,cmds,List.of(cierre,rev));
            guardaEsperas.exigirSinEsperas();

        }

    }
    @Test @Order(88) void anulacionRechazosSinEfectos() throws Exception {
        creditoC4Bootstrap();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-diag-rechazos");
        int g=c5Guia(cmds,c,"950091","100","2026-01-01"),otro=c5Guia(cmds,c,"950092","100","2026-01-01");
        var pago=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40"),"seller.test","anu-dr-pago",201);
        int fuente=json.readTree(pago.recibo()).get("pagoId").asInt();
        c5Comando(cmds,"POST",anulacionRuta(g),anulacionBody(g),"admin.test","anu-dr-cierre",201);
        var r=c5Leer(c);com.lionsun.testsupport.ConciliacionFinanciera.comprobar(r,"100","40");
        assertEquals(c5Dinero("0"),r.guias().get(g).vigente());assertEquals(c5Dinero("0"),r.guias().get(g).saldo());
        assertEquals(c5Dinero("0"),r.aplicado());assertEquals(c5Dinero("40"),r.pagos().get(fuente).disponible());
        var antes=c5Snapshot(c);long ver=c5Get("/api/guias/"+g).get("version").asLong();
        assertEquals(409,customer("POST","/api/cobranzas",manual(c,"10","["+destino(g,"5")+","+destino(otro,"5")+"]"),"seller.test","anu-dr-manual",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"admin.test","anu-dr-c4",true).statusCode());
        assertEquals(409,customer("PATCH","/api/guias/"+g+"/importe",importeRequest(ver,"10"),"admin.test","anu-dr-importe",true).statusCode());
        assertEquals(409,customer("PATCH","/api/guias/"+g,"{\"version\":"+ver+",\"motivo\":\"Cambio\",\"observaciones\":\"Texto\"}","admin.test","anu-dr-basica",true).statusCode());
        assertEquals(antes,c5Snapshot(c));creditoC4Pool();

    }
    @Test @Order(89) void anulacionPagoParcialConcilia() throws Exception {
        creditoC4Bootstrap(); // No habilitar SNAPSHOT ni ejecutar ALTER DATABASE para este tramo.
        var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-diag-minimo");
        int g=c5Guia(cmds,c,"950090","100","2026-01-01");
        var pago=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40"),"seller.test","anu-diag-pago",201);
        int fuente=json.readTree(pago.recibo()).get("pagoId").asInt();
        var anterior=c5Leer(c);com.lionsun.testsupport.ConciliacionFinanciera.comprobar(anterior,"60","0");
        var cierre=c5Comando(cmds,"POST",anulacionRuta(g),anulacionBody(g),"admin.test","anu-diag-cierre",201);
        var recibo=json.readTree(cierre.recibo());c5Importe(c5Dinero("100"),recibo.get("importeAjuste"));
        c5Importe(c5Dinero("40"),recibo.get("creditoLiberado"));assertEquals(1,recibo.get("compensaciones").size());
        var finalizado=c5Leer(c);com.lionsun.testsupport.ConciliacionFinanciera.comprobar(finalizado,"0","40");
        assertEquals(c5Dinero("40"),finalizado.originales());assertEquals(c5Dinero("0"),finalizado.revertidos());
        assertEquals(c5Dinero("0"),finalizado.aplicado());assertEquals(c5Dinero("40"),finalizado.pagos().get(fuente).disponible());
        assertEquals(1,finalizado.pagos().size());assertEquals(c5Dinero("0"),finalizado.guias().get(g).vigente());
        assertEquals("ANULADA",c5Get("/api/guias/"+g).get("estado").asText());
        creditoC4Pool();
    }
    private String anulacionBody(int g) throws Exception {return "{\"version\":"+c5Get("/api/guias/"+g).get("version").asLong()+",\"motivo\":\"Mercaderia rechazada\"}";}
    @Test @Order(90) void anulacionV10SinPagosYSeguridad() throws Exception {
        c5Iniciar();assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE version='10' AND success=1"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.ajuste') AND name='uq_ajuste_anulacion' AND is_unique=1 AND has_filter=1"));
        var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-sin-pagos"),g=c5Guia(cmds,c,"950001","100","2026-01-01");
        String ruta=anulacionRuta(g),body=anulacionBody(g);var antes=c5Snapshot(c);
        assertEquals(401,client.send(customerRequest("POST",ruta,body,null,"anu-sin",true),HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(403,customer("POST",ruta,body,"seller.test","anu-sin",true).statusCode());
        assertEquals(403,customer("POST",ruta,body,"admin.test","anu-sin",false).statusCode());
        assertEquals(400,customer("POST",ruta,body.replace("Mercaderia rechazada"," "),"admin.test","anu-sin",true).statusCode());
        assertEquals(400,customer("POST",ruta,body.replace("}",",\"actor\":1}"),"admin.test","anu-sin",true).statusCode());
        assertEquals(400,customer("POST",ruta,body,"admin.test",null,true).statusCode());
        assertEquals(404,customer("POST",anulacionRuta(2147483647),body,"admin.test","anu-inexistente",true).statusCode());
        assertEquals(409,customer("POST",ruta,body.replace("\"version\":0","\"version\":99"),"admin.test","anu-sin",true).statusCode());
        assertEquals(antes,c5Snapshot(c));
        var ok=c5Comando(cmds,"POST",ruta,body,"admin.test","anu-sin",201);var recibo=json.readTree(ok.recibo());
        c5Importe(c5Dinero("100"),recibo.get("importeAjuste"));c5Importe(c5Dinero("0"),recibo.get("creditoLiberado"));
        var vista=c5Get("/api/guias/"+g);assertEquals("ANULADA",vista.get("estado").asText());assertEquals(recibo.get("operacionId"),vista.get("operacionAnulacionId"));
        assertEquals(recibo.get("fechaEfectiva"),vista.get("fechaAnulacion"));assertEquals(1,vista.get("version").asInt());c5Conciliar(c,"0","0","0","0",0);
        assertEquals(409,customer("POST",ruta,anulacionBody(g),"admin.test","anu-otra",true).statusCode());
        assertEquals(409,customer("POST",ruta,body.replace("rechazada","extraviada"),"admin.test","anu-sin",true).statusCode());
        assertEquals(409,customer("POST","/api/guias","{\"clienteId\":"+c+",\"numeroGuia\":\"950001\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":1,\"importeTotal\":10}","admin.test","anu-numero",true).statusCode());
        int op=recibo.get("operacionId").asInt();
        ejecutarSql("UPDATE dbo.venta SET operacion_anulacion_id=NULL WHERE id="+g);
        try {assertEquals(500,get("/api/guias/"+g,"admin.test",password).statusCode());assertEquals(500,get("/api/clientes/"+c+"/estado-cuenta","admin.test",password).statusCode());assertEquals(500,get("/api/clientes/deudores","admin.test",password).statusCode());}
        finally {ejecutarSql("UPDATE dbo.venta SET operacion_anulacion_id="+op+" WHERE id="+g);}
        var ingreso=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"5"),"seller.test","anu-sin-fifo",201);c5Conciliar(c,"0","5","5","0",1);
        long versionCliente=c5Get("/api/clientes/"+c).get("version").asLong();
        c5Comando(cmds,"PATCH","/api/clientes/"+c+"/estado","{\"version\":"+versionCliente+",\"activo\":false,\"motivo\":\"Baja administrativa\"}","admin.test","anu-inactivo",200);
        var intacto=c5Snapshot(c);assertEquals(403,customer("POST","/api/cobranzas",fifo(c,"1"),"seller.test","anu-inactivo-no",true).statusCode());assertEquals(intacto,c5Snapshot(c));
        var autorizado=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"1"),"admin.test","anu-inactivo-si",201);c5Conciliar(c,"0","6","6","0",2);
        c5Replays(c,cmds,List.of(ok,ingreso,autorizado));
    }
    @Test @Order(91) void anulacionCicloFuentesYReversion() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-ciclo");
        var p0=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"200"),"seller.test","anu-p0",201);int fuente=json.readTree(p0.recibo()).get("pagoId").asInt();
        int g=c5Guia(cmds,c,"950010","100","2026-01-01"),otro=c5Guia(cmds,c,"950011","100","2026-01-01");
        var p1=c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40"),"seller.test","anu-p1",201);int pago=json.readTree(p1.recibo()).get("pagoId").asInt();
        var a=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"30"),"seller.test","anu-c4",201);
        var cor=corregirConPagos(cmds,g,"60","anu-cor");c5Conciliar(c,"100","180","240","0",2);
        var anu=c5Comando(cmds,"POST",anulacionRuta(g),anulacionBody(g),"admin.test","anu-cierre",201);var recibo=json.readTree(anu.recibo());
        assertEquals(2,recibo.get("compensaciones").size());c5Importe(c5Dinero("60"),recibo.get("creditoLiberado"));c5Conciliar(c,"100","240","240","0",2);
        var antes=c5Snapshot(c);long ver=c5Get("/api/guias/"+g).get("version").asLong();
        assertEquals(409,customer("POST","/api/cobranzas",cobro(c,g,"10"),"admin.test","anu-no-guia",true).statusCode());
        assertEquals(409,customer("POST","/api/cobranzas",manual(c,"10","["+destino(g,"5")+","+destino(otro,"5")+"]"),"seller.test","anu-no-manual",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"admin.test","anu-no-c4",true).statusCode());
        assertEquals(409,customer("PATCH","/api/guias/"+g+"/importe",importeRequest(ver,"10"),"admin.test","anu-no-importe",true).statusCode());
        assertEquals(409,customer("PATCH","/api/guias/"+g,"{\"version\":"+ver+",\"motivo\":\"Cambio\",\"observaciones\":\"Texto\"}","admin.test","anu-no-basica",true).statusCode());
        assertEquals(antes,c5Snapshot(c));
        var nuevo=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"10"),"seller.test","anu-fifo",201);c5Conciliar(c,"90","240","250","0",3);
        var r0=c5Comando(cmds,"POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","anu-rev0",201);assertEquals(0,json.readTree(r0.recibo()).get("aplicaciones").size());c5Conciliar(c,"90","40","250","200",3);
        var uso=c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(otro,"20"),"seller.test","anu-reuso",201);c5Conciliar(c,"70","20","250","200",3);
        var r1=c5Comando(cmds,"POST",rutaReversion(pago),MOTIVO_REV,"admin.test","anu-rev1",201);c5Conciliar(c,"90","0","250","240",3);
        c5Replays(c,cmds,List.of(p0,p1,a,cor,anu,nuevo,r0,uso,r1));
    }
    @Test @Order(92) void anulacionParcialYRollback() throws Exception {
        c5Iniciar();var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-rollback"),g=c5Guia(cmds,c,"950020","100.01","2026-01-01");
        c5Comando(cmds,"POST","/api/cobranzas",cobro(c,g,"40.01"),"seller.test","anu-rollback-pago",201);String ruta=anulacionRuta(g),body=anulacionBody(g);
        for(String tabla:List.of("ajuste","compensacion_aplicacion","historial_cambio","operacion")) {
            var antes=c5Snapshot(c);String check=tabla.equals("ajuste")?"tipo<>'ANULACION'":tabla.equals("compensacion_aplicacion")?"monto<>40.01":tabla.equals("historial_cambio")?"venta_id IS NULL OR venta_id<>"+g:"tipo<>'ANULAR_GUIA' OR recibo_json='{}'";
            ejecutarSql("ALTER TABLE dbo."+tabla+" WITH NOCHECK ADD CONSTRAINT ck_anu_fallo CHECK("+check+")");
            try {assertEquals(500,customer("POST",ruta,body,"admin.test","anu-rollback",true).statusCode());assertEquals(antes,c5Snapshot(c));assertTrue(c5Get("/api/guias/"+g).get("operacionAnulacionId").isNull());}
            finally {ejecutarSql("ALTER TABLE dbo."+tabla+" DROP CONSTRAINT ck_anu_fallo");}
        }
        var ok=c5Comando(cmds,"POST",ruta,body,"admin.test","anu-rollback",201);c5Conciliar(c,"0","40.01","40.01","0",1);c5Replays(c,cmds,List.of(ok));
    }
    @Test @Order(93) void anulacionCarrerasFinancieras() throws Exception {
        c5Iniciar();
        for(int modo=0;modo<5;modo++) {
            var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-race-"+modo);
            var p=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"150"),"seller.test","anu-race-p-"+modo,201);int pago=json.readTree(p.recibo()).get("pagoId").asInt();
            int g=c5Guia(cmds,c,"95003"+modo,"100","2026-01-01");c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"60"),"seller.test","anu-race-uso-"+modo,201);
            String ruta=anulacionRuta(g),body=anulacionBody(g),metodoB=modo==3?"PATCH":"POST";
            String rutaB=modo==0?"/api/cobranzas":modo==1?creditoC4Ruta(c):modo==2?rutaReversion(pago):modo==3?"/api/guias/"+g+"/importe":ruta;
            String bodyB=modo==0?cobro(c,g,"20"):modo==1?creditoC4Body(g,"20"):modo==2?MOTIVO_REV:modo==3?importeRequest(c5Get("/api/guias/"+g).get("version").asLong(),"70"):body;
            String ka="anu-race-a-"+modo,kb="anu-race-b-"+modo;
            Object servicio=context.getBean(com.lionsun.guias.service.AnulacionGuiaService.class);
            Object otro=modo==0?context.getBean(com.lionsun.cobranzas.service.PagoService.class):modo==1?context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class):modo==2?context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class):modo==3?context.getBean(com.lionsun.guias.service.GuiaService.class):servicio;
            var requestA=customerRequest("POST",ruta,body,"admin.test",ka,true);
            var requestB=customerRequest(metodoB,rutaB,bodyB,"admin.test",kb,true);
            guardaEsperas.exigirSinEsperas();
            var rr=creditoC4Competir(requestA,requestB,servicio,otro);
            int sa=rr.get(0).statusCode(),sb=rr.get(1).statusCode();
            assertTrue(List.of(201,409).contains(sa),rr.get(0).body());assertTrue(List.of(modo==3?200:201,409).contains(sb),rr.get(1).body());
            if(modo==0){assertEquals(sa==201?409:201,sb);c5Conciliar(c,sa==201?"0":"20",sa==201?"150":"90",sa==201?"150":"170","0",sa==201?1:2);}
            if(modo==1){assertEquals(sa==201?409:201,sb);c5Conciliar(c,sa==201?"0":"20",sa==201?"150":"70","150","0",1);}
            if(modo==2){assertEquals(201,sb);c5Conciliar(c,sa==201?"0":"100","0","150","150",1);}
            if(modo==3){assertEquals(sa==201?409:200,sb);c5Conciliar(c,sa==201?"0":"10",sa==201?"150":"90","150","0",1);}
            if(modo==4){assertEquals(sa==201?409:201,sb);c5Conciliar(c,"0","150","150","0",1);}
            var repetir=new ArrayList<ComandoC5>();
            for(int i=0;i<2;i++){String k=i==0?ka:kb;int s=rr.get(i).statusCode();if(s==409){assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='"+k+"'"));continue;}var cmd=new ComandoC5(i==0?"POST":metodoB,i==0?ruta:rutaB,i==0?body:bodyB,"admin.test",k,rr.get(i).body(),s);cmds.add(cmd);repetir.add(cmd);}
            c5Replays(c,cmds,repetir);
            guardaEsperas.exigirSinEsperas();
        }
    }
    @Test @Order(95) void anulacionPendienteC4() throws Exception {
        c5Iniciar();
        guardaEsperas.exigirSinEsperas();anulacionCarreraPendiente(1);
    }
    private void anulacionCarreraPendiente(int modo) throws Exception {

        var cmds=new ArrayList<ComandoC5>();int c=c5Cliente(cmds,"anu-pendiente-"+modo);
        var p=c5Comando(cmds,"POST","/api/cobranzas",fifo(c,"150"),"seller.test","anu-pend-p-"+modo,201);
        int pago=json.readTree(p.recibo()).get("pagoId").asInt();
        String numero="95100"+modo;int g=c5Guia(cmds,c,numero,"100","2026-01-01");
        c5Comando(cmds,"POST",creditoC4Ruta(c),creditoC4Body(g,"60"),"seller.test","anu-pend-uso-"+modo,201);
        long version=c5Get("/api/guias/"+g).get("version").asLong();
        String ruta=anulacionRuta(g),body="{\"version\":"+version+",\"motivo\":\"Mercaderia rechazada\"}";
        String metodoB=modo==3?"PATCH":"POST",rutaB=modo==1?creditoC4Ruta(c):modo==2?rutaReversion(pago):modo==3?"/api/guias/"+g+"/importe":ruta;
        String bodyB=modo==1?creditoC4Body(g,"20"):modo==2?MOTIVO_REV:modo==3?importeRequest(version,"70"):body;
        String ka="anu-pend-a-"+modo,kb="anu-pend-b-"+modo;
        Object servicio=context.getBean(com.lionsun.guias.service.AnulacionGuiaService.class);
        Object otro=modo==1?context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class):modo==2?context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class):modo==3?context.getBean(com.lionsun.guias.service.GuiaService.class):servicio;
        var a=customerRequest("POST",ruta,body,"admin.test",ka,true);var b=customerRequest(metodoB,rutaB,bodyB,"admin.test",kb,true);
        guardaEsperas.exigirSinEsperas();var rr=creditoC4Competir(a,b,servicio,otro);guardaEsperas.exigirSinEsperas();
        int sa=rr.get(0).statusCode(),sb=rr.get(1).statusCode();

        assertTrue(List.of(201,409).contains(sa),rr.get(0).body());
        assertTrue(List.of(modo==3?200:201,409).contains(sb),rr.get(1).body());
        if(modo==2)assertEquals(201,sb);
        else if(modo==4)assertEquals(sa==201?409:201,sb);
        else if(sa==409)assertEquals(modo==3?200:201,sb);
        var repetir=new ArrayList<ComandoC5>();
        for(int i=0;i<2;i++) {
            int status=rr.get(i).statusCode();String clave=i==0?ka:kb;
            if(status==409){assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='"+clave+"'"));continue;}
            var cmd=new ComandoC5(i==0?"POST":metodoB,i==0?ruta:rutaB,i==0?body:bodyB,"admin.test",clave,rr.get(i).body(),status);
            cmds.add(cmd);repetir.add(cmd);
        }
        if(sa==409&&modo!=4) {
            var vigente=c5Get("/api/guias/"+g);assertTrue(vigente.get("operacionAnulacionId").isNull());
            assertTrue(vigente.get("version").asLong()>version);
            // Completar tras conflicto optimista: otra operación, no otra carrera.
            var cierre=c5Comando(cmds,"POST",ruta,anulacionBody(g),"admin.test","anu-pend-completar-"+modo,201);repetir.add(cierre);
            if(modo==3)c5Importe(c5Dinero("70"),json.readTree(cierre.recibo()).get("importeAjuste"));

        }
        var r=c5Conciliar(c,"0",modo==2?"0":"150","150",modo==2?"150":"0",1);
        assertEquals(c5Dinero("0"),r.aplicado());assertEquals(c5Dinero("0"),r.guias().get(g).vigente());
        assertEquals(c5Dinero(modo==2?"0":"150"),r.pagos().get(pago).disponible());
        var guia=c5Get("/api/guias/"+g);assertEquals("ANULADA",guia.get("estado").asText());assertTrue(guia.get("operacionAnulacionId").asInt()>0);
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+g+" AND tipo='ANULACION'"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.venta WHERE numero_guia='"+numero+"'"));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE operacion_id="+guia.get("operacionAnulacionId").asInt()));
        c5Replays(c,cmds,repetir);guardaEsperas.exigirSinEsperas();creditoC4Pool();

    }
    @Test @Order(96) void anulacionPendienteC2() throws Exception {
        c5Iniciar();guardaEsperas.exigirSinEsperas();anulacionCarreraPendiente(2);
    }
    @Test @Order(97) void anulacionPendienteCorreccion() throws Exception {
        c5Iniciar();guardaEsperas.exigirSinEsperas();anulacionCarreraPendiente(3);
    }
    @Test @Order(98) void anulacionPendienteDoble() throws Exception {
        c5Iniciar();guardaEsperas.exigirSinEsperas();anulacionCarreraPendiente(4);
    }
    private void creditoC4Bootstrap() {
        if(users().findByUsername("admin.test").isEmpty())bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
    }
    private String creditoC4Ruta(int c) {return "/api/clientes/"+c+"/credito/aplicaciones";}
    private String creditoC4Body(int g,String m) {return "{\"guiaId\":"+g+",\"monto\":"+m+",\"motivo\":\"Aplicar saldo\"}";}
    private HttpResponse<String> creditoC4Ingreso(int c,String m,String fecha,String clave) throws Exception {
        var r=customer("POST","/api/cobranzas",fifo(c,m).replace("2026-01-02",fecha),"seller.test",clave,true);
        assertEquals(201,r.statusCode(),r.body());return r;
    }
    private void creditoC4Pool() {
        var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
        assertEquals(0,pool.getActiveConnections());assertEquals(0,pool.getThreadsAwaitingConnection());
    }
    @Test @Order(70) void creditoC4Migracion() throws Exception {
        creditoC4Bootstrap();assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE version='9' AND success=1"));
        int actor=users().findByUsername("seller.test").orElseThrow().getId();
        try(var conn=connection();var st=conn.createStatement()) {
            conn.setAutoCommit(false);
            String base="INSERT dbo.operacion(actor_id,tipo,clave_idempotencia,huella_comando,motivo,registrado_en,recibo_json) VALUES ("+actor+",'APLICAR_CREDITO','c4-v9',HASHBYTES('SHA2_256','c4'),";
            try {assertThrows(SQLException.class,()->st.execute(base+"NULL,SYSUTCDATETIME(),'{}')"));} finally {conn.rollback();}
            try {st.execute(base+"N'Motivo',SYSUTCDATETIME(),'{}')");} finally {conn.rollback();}
        }
        int c=crearClienteBusqueda("C4 preparación",null,"c4-preparacion");guiaCobro(c,"920000");creditoC4Pool();
    }
    @Test @Order(71) void creditoC4FuentesConsultasYReversion() throws Exception {
        c5Iniciar();
        int c=crearClienteBusqueda("C4 fuentes",null,"c4-fuentes");
        var a=creditoC4Ingreso(c,"100","2026-01-02","c4-a");
        var b=creditoC4Ingreso(c,"250","2026-01-01","c4-b");
        var d=creditoC4Ingreso(c,"50","2026-01-01","c4-d");
        int pa=json.readTree(a.body()).get("pagoId").asInt(),pb=json.readTree(b.body()).get("pagoId").asInt(),pd=json.readTree(d.body()).get("pagoId").asInt();
        int g=guiaCobro(c,"920001");
        assertEquals(200,customer("PATCH","/api/guias/"+g+"/importe",importeRequest(0,"800"),"seller.test","c4-importe",true).statusCode());
        var ultimo=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body()).get("ultimoPago");
        int pagosAntes=scalar("SELECT COUNT(*) FROM dbo.pago"),cobranzasAntes=scalar("SELECT COUNT(*) FROM dbo.cobranza");
        var r=customer("POST",creditoC4Ruta(c),creditoC4Body(g,"300.25"),"seller.test","c4-aplicar",true);
        assertEquals(201,r.statusCode(),r.body());var recibo=json.readTree(r.body());assertEquals(1,recibo.get("versionContrato").asInt());
        assertEquals(0,new java.math.BigDecimal("99.75").compareTo(recibo.get("creditoRestante").decimalValue()));
        assertEquals(0,new java.math.BigDecimal("499.75").compareTo(recibo.get("saldoGuia").decimalValue()));
        var apps=recibo.get("aplicaciones");assertEquals(3,apps.size());
        assertEquals(List.of(pb,pd,pa),java.util.stream.IntStream.range(0,3).map(i->apps.get(i).get("pagoId").asInt()).boxed().toList());
        for(int i=0;i<3;i++)assertEquals(i+1,apps.get(i).get("secuencia").asInt());
        assertEquals(recibo.get("fechaEfectiva").asText(),java.time.Instant.parse(recibo.get("registradoEn").asText()).atZone(java.time.ZoneId.of("America/Lima")).toLocalDate().toString());
        var replay=customer("POST",creditoC4Ruta(c),creditoC4Body(g,"300.250"),"seller.test","c4-aplicar",true);
        assertEquals(201,replay.statusCode());assertEquals(r.body(),replay.body());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"300.26"),"seller.test","c4-aplicar",true).statusCode());
        var cuenta=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());assertEquals(ultimo,cuenta.get("ultimoPago"));
        assertEquals(0,new java.math.BigDecimal("99.75").compareTo(cuenta.get("creditoDisponible").decimalValue()));
        assertEquals(200,get("/api/clientes/"+c+"/credito/movimientos","seller.test",password).statusCode());
        var movimientos=json.readTree(get("/api/clientes/"+c+"/credito/movimientos","seller.test",password).body()).get("content");
        assertEquals(3,java.util.stream.IntStream.range(0,movimientos.size()).filter(i->movimientos.get(i).get("tipoOperacion").asText().equals("APLICAR_CREDITO")).count());
        var hist=json.readTree(get("/api/cobranzas/"+json.readTree(b.body()).get("cobranzaId").asInt(),"seller.test",password).body());
        assertEquals("POSTERIOR",hist.get("pago").get("aplicaciones").get(0).get("origen").asText());
        assertEquals("APLICAR_CREDITO",hist.get("pago").get("aplicaciones").get(0).get("tipoOperacion").asText());
        // Consumir exactamente el remanente, sin tocar los ingresos originales.
        var exacta=customer("POST",creditoC4Ruta(c),creditoC4Body(g,"99.75"),"admin.test","c4-exacto",true);
        assertEquals(201,exacta.statusCode());assertEquals(0,json.readTree(exacta.body()).get("creditoRestante").decimalValue().signum());
        assertEquals(pagosAntes,scalar("SELECT COUNT(*) FROM dbo.pago"));assertEquals(cobranzasAntes,scalar("SELECT COUNT(*) FROM dbo.cobranza"));
        assertEquals(400,deudaHttp(get("/api/clientes/deudores?size=100","seller.test",password).body(),c));
        assertEquals(201,customer("POST",rutaReversion(pb),MOTIVO_REV,"admin.test","c4-revertir-fuente",true).statusCode());
        assertEquals(650,deudaHttp(get("/api/clientes/deudores?size=100","seller.test",password).body(),c));
        assertEquals(r.body(),customer("POST",creditoC4Ruta(c),creditoC4Body(g,"300.25"),"seller.test","c4-aplicar",true).body());
        assertEquals(b.body(),customer("POST","/api/cobranzas",fifo(c,"250").replace("2026-01-02","2026-01-01"),"seller.test","c4-b",true).body());
        assertEquals(0,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").decimalValue().signum());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE operacion_id="+recibo.get("operacionId").asInt()+" AND cliente_id="+c+" AND pago_id IS NULL AND venta_id IS NULL"));
        creditoC4Pool();
    }
    @Test @Order(72) void creditoC4ValidacionesYRollback() throws Exception {
        creditoC4Bootstrap();int c=crearClienteBusqueda("C4 validación",null,"c4-validacion");
        var ingreso=creditoC4Ingreso(c,"120.50","2026-01-02","c4-val-ingreso");int g=guiaCobro(c,"920010");
        int otro=crearClienteBusqueda("C4 otro",null,"c4-otro"),ajena=guiaCobro(otro,"920011");
        assertEquals(403,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"seller.test","c4-csrf",false).statusCode());
        for(String m:List.of("0","-1","0.001","100000000000000000.00"))assertEquals(400,customer("POST",creditoC4Ruta(c),creditoC4Body(g,m),"seller.test","c4-invalido",true).statusCode());
        assertEquals(400,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1").replace("Aplicar saldo","  "),"seller.test","c4-motivo",true).statusCode());
        assertEquals(404,customer("POST",creditoC4Ruta(2147483647),creditoC4Body(g,"1"),"seller.test","c4-no-cliente",true).statusCode());
        assertEquals(404,customer("POST",creditoC4Ruta(c),creditoC4Body(2147483647,"1"),"seller.test","c4-no-guia",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(ajena,"1"),"seller.test","c4-ajena",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"101"),"seller.test","c4-saldo",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(otro),creditoC4Body(ajena,"1"),"seller.test","c4-sin-credito",true).statusCode());
        var tablas=List.of("operacion","cobranza","pago","aplicacion_pago","historial_cambio");
        for(String fallo:List.of("aplicacion_pago","historial_cambio","operacion")) {
            var antes=new ArrayList<Integer>();for(String t:tablas)antes.add(scalar("SELECT COUNT(*) FROM dbo."+t));
            String check=switch(fallo){case "aplicacion_pago"->"venta_id<>"+g;case "historial_cambio"->"cliente_id IS NULL OR cliente_id<>"+c;default->"tipo<>'APLICAR_CREDITO' OR recibo_json='{}'";};
            ejecutarSql("ALTER TABLE dbo."+fallo+" WITH NOCHECK ADD CONSTRAINT ck_c4_failure CHECK("+check+")");
            try {
                assertEquals(500,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"100"),"seller.test","c4-rollback",true).statusCode());
                for(int i=0;i<tablas.size();i++)assertEquals(antes.get(i),scalar("SELECT COUNT(*) FROM dbo."+tablas.get(i)));
                assertEquals(100,getJsonGuia("/api/guias/"+g).get("saldoPendiente").asInt());
                assertEquals(0,new java.math.BigDecimal("120.50").compareTo(json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").decimalValue()));
            } finally {ejecutarSql("ALTER TABLE dbo."+fallo+" DROP CONSTRAINT ck_c4_failure");}
        }
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+c);
        assertEquals(201,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"100"),"seller.test","c4-rollback",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"seller.test","c4-saldada",true).statusCode());
        int fuente=json.readTree(ingreso.body()).get("pagoId").asInt();
        assertEquals(201,customer("POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","c4-val-revertir",true).statusCode());
        assertEquals(409,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"admin.test","c4-credito-insuficiente",true).statusCode());
        creditoC4Pool();
    }
    @Test @Order(73) void creditoC4Carreras() throws Exception {
        creditoC4Bootstrap();
        for(int modo=0;modo<3;modo++) {
            int c=crearClienteBusqueda("C4 carrera "+modo,null,"c4-carrera-"+modo);
            var ingreso=creditoC4Ingreso(c,"100","2026-01-02","c4-race-ingreso-"+modo);
            int fuente=json.readTree(ingreso.body()).get("pagoId").asInt(),g=guiaCobro(c,"92002"+modo);
            assertEquals(200,customer("PATCH","/api/guias/"+g+"/importe",importeRequest(0,"200"),"seller.test","c4-race-importe-"+modo,true).statusCode());
            var a=customerRequest("POST",creditoC4Ruta(c),creditoC4Body(g,"80"),"seller.test","c4-race-a-"+modo,true);
            var b=modo==0?customerRequest("POST",creditoC4Ruta(c),creditoC4Body(g,"80"),"admin.test","c4-race-b-0",true)
              :modo==1?customerRequest("POST","/api/cobranzas",cobro(c,g,"50"),"admin.test","c4-race-b-1",true)
              :customerRequest("POST",rutaReversion(fuente),MOTIVO_REV,"admin.test","c4-race-b-2",true);
            Object servicio=context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class);
            Object otro=modo==0?servicio:modo==1?context.getBean(com.lionsun.cobranzas.service.PagoService.class):context.getBean(com.lionsun.cobranzas.service.ReversionPagoService.class);
            var r=creditoC4Competir(a,b,servicio,otro);
            Files.writeString(Path.of("target/c4-carrera-"+modo+".txt"),"A="+r.get(0).statusCode()+"\nB="+r.get(1).statusCode());
            if(modo==0)assertEquals(List.of(201,409),r.stream().map(HttpResponse::statusCode).sorted().toList(),r.toString());
            else if(modo==1)assertEquals(List.of(201,201),r.stream().map(HttpResponse::statusCode).toList(),r.toString());
            else {assertEquals(201,r.get(1).statusCode(),r.get(1).body());assertTrue(List.of(201,409).contains(r.get(0).statusCode()),r.get(0).body());}
            int esperado=modo==0?120:modo==1?70:200;
            assertEquals(esperado,getJsonGuia("/api/guias/"+g).get("saldoPendiente").asInt());
            assertEquals(modo==2?0:20,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
            assertEquals(modo==1?2:1,scalar("SELECT COUNT(*) FROM dbo.pago p JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id="+c));
            for(int i=0;i<2;i++) {
                String key="c4-race-"+(i==0?"a-":"b-")+modo;
                assertEquals(r.get(i).statusCode()==201?1:0,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='"+key+"'"));
            }
            if(r.get(0).statusCode()==201)assertEquals(r.get(0).body(),customer("POST",creditoC4Ruta(c),creditoC4Body(g,"80"),"seller.test","c4-race-a-"+modo,true).body());
            creditoC4Pool();
        }
    }
    private List<HttpResponse<String>> creditoC4Competir(HttpRequest a,HttpRequest b,Object uno,Object dos) throws Exception {
        var httpA=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        var httpB=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        a=ownCsrf(httpA,a);b=ownCsrf(httpB,b);
        guardaEsperas.exigirSinEsperas();
        var entradas=new java.util.concurrent.CountDownLatch(2);
        var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor((org.aopalliance.intercept.MethodInterceptor)inv->{
            if(Set.of("aplicar","registrar","revertir","corregirImporte","anular").contains(inv.getMethod().getName())) {
                assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
                entradas.countDown();if(!entradas.await(10,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("Faltó contendiente C4 antes de transacción");
            }
            return inv.proceed();
        });
        var proxyA=(org.springframework.aop.framework.Advised)uno;
        var proxyB=(org.springframework.aop.framework.Advised)dos;
        proxyA.addAdvisor(0,advisor);if(uno!=dos)proxyB.addAdvisor(0,advisor);
        try {
            var etapaA=etapaPrueba("HTTP:CARRERA:A");var etapaB=etapaPrueba("HTTP:CARRERA:B");
            var fa=httpA.sendAsync(a,HttpResponse.BodyHandlers.ofString()).whenComplete((r,e)->etapaA.close());
            var fb=httpB.sendAsync(b,HttpResponse.BodyHandlers.ofString()).whenComplete((r,e)->etapaB.close());
            return List.of(fa.get(30,java.util.concurrent.TimeUnit.SECONDS),fb.get(30,java.util.concurrent.TimeUnit.SECONDS));
        } finally {proxyA.removeAdvisor(advisor);if(uno!=dos)proxyB.removeAdvisor(advisor);}
    }
    @Test @Order(74) void creditoC4Seguridad() throws Exception {
        int operacionesAntes=scalar("SELECT COUNT(*) FROM dbo.operacion WHERE tipo='APLICAR_CREDITO'");
        creditoC4Bootstrap();int c=crearClienteBusqueda("C4 seguridad",null,"c4-seguridad"),g=guiaCobro(c,"920030");
        var sinAuth=customerRequest("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),null,"c4-seguridad-clave",true);
        assertEquals(401,client.send(sinAuth,HttpResponse.BodyHandlers.ofString()).statusCode());
        var inactivo=customerRequest("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"inactive.test","c4-seguridad-clave",true);
        assertEquals(401,client.send(inactivo,HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(400,customer("POST",creditoC4Ruta(c),creditoC4Body(g,"1"),"seller.test",null,true).statusCode());
        var servicio=context.getBean(com.lionsun.cobranzas.service.AplicacionCreditoService.class);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",List.of()));
        try {
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->servicio.aplicar(c,"c4-sin-rol",new com.lionsun.cobranzas.dto.AplicarCreditoRequest(g,java.math.BigDecimal.ONE,"Motivo")));
        } finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        assertEquals(operacionesAntes,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE tipo='APLICAR_CREDITO'"));creditoC4Pool();
    }
    @Test @Order(60) void cobranzaCreditoC3Preparacion() throws Exception {
        if(users().findByUsername("admin.test").isEmpty())bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
        assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
        Files.writeString(Path.of("target/c3-preparacion-etapas.txt"),"inicio\n");
        // Misma forma del fixture histórico, con claves y números propios de C3.
        int c=crearClienteBusqueda("C3 preparación",null,"c3-preparacion-client");
        Files.writeString(Path.of("target/c3-preparacion-etapas.txt"),"cliente creado\n",StandardOpenOption.APPEND);
        int a=guiaCobro(c,"910010");
        Files.writeString(Path.of("target/c3-preparacion-etapas.txt"),"primera guía creada\n",StandardOpenOption.APPEND);
        int b=guiaCobro(c,"910011");
        assertEquals(100,getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt());
        assertEquals(100,getJsonGuia("/api/guias/"+b).get("saldoPendiente").asInt());
        var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
        assertEquals(0,pool.getActiveConnections());assertEquals(0,pool.getThreadsAwaitingConnection());
        try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery(
            "SELECT COUNT(*) FROM sys.dm_exec_sessions WHERE database_id=DB_ID() AND session_id<>@@SPID AND is_user_process=1 AND open_transaction_count>0")) {
            assertTrue(conn.getAutoCommit());assertTrue(rs.next());assertEquals(0,rs.getInt(1));
        }
        Files.writeString(Path.of("target/c3-preparacion-etapas.txt"),"dos guías; sin transacciones abiertas ni conexiones prestadas\n",StandardOpenOption.APPEND);
    }
    @Test @Order(61) void cobranzaCreditoC3DistribucionYConsultas() throws Exception {
        c5Iniciar();
        int c=crearClienteBusqueda("C3 prioridad",null,"c3-cliente");
        int a=guiaCobro(c,"910123"),b=guiaCobro(c,"910100"),d=guiaCobro(c,"910110");
        assertEquals(200,customer("PATCH","/api/guias/"+a,"{\"version\":0,\"motivo\":\"Entrega\",\"fechaEntrega\":\"2026-02-01\"}","seller.test","c3-fecha",true).statusCode());
        // Crédito anterior de dinero real: no debe consumirse al recibir otro pago.
        int previo=crearClienteBusqueda("C3 sin deuda",null,"c3-vacio");
        var ingreso=customer("POST","/api/cobranzas",fifo(previo,"25.15"),"seller.test","c3-credito-previo",true);
        assertEquals(201,ingreso.statusCode(),ingreso.body());
        var sinApps=json.readTree(ingreso.body());assertEquals(4,sinApps.get("versionContrato").asInt());assertEquals(0,sinApps.get("aplicaciones").size());
        assertEquals("FIFO",sinApps.get("modoDistribucion").asText());
        assertEquals(0,new java.math.BigDecimal("25.15").compareTo(sinApps.get("creditoGenerado").decimalValue()));
        assertEquals(0,json.readTree(get("/api/cobranzas/"+sinApps.get("cobranzaId").asInt(),"seller.test",password).body()).get("pago").get("aplicaciones").size());
        int nueva=guiaCobro(previo,"910120");
        var nuevo=customer("POST","/api/cobranzas",cobro(previo,nueva,"10"),"seller.test","c3-no-consumo",true);
        assertEquals(201,nuevo.statusCode());assertEquals(90,json.readTree(nuevo.body()).get("saldoPendiente").asInt());
        assertEquals(0,new java.math.BigDecimal("25.15").compareTo(json.readTree(get("/api/clientes/"+previo+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").decimalValue()));
        assertEquals(ingreso.body(),customer("POST","/api/cobranzas",fifo(previo,"25.150"),"seller.test","c3-credito-previo",true).body());
        var respuesta=customer("POST","/api/cobranzas",cobro(c,a,"250"),"seller.test","c3-prioridad",true);
        assertEquals(201,respuesta.statusCode(),respuesta.body());var recibo=json.readTree(respuesta.body());
        assertEquals(4,recibo.get("versionContrato").asInt());assertEquals("GUIA",recibo.get("modoDistribucion").asText());
        var apps=recibo.get("aplicaciones");assertEquals(3,apps.size());
        assertEquals(List.of(a,b,d),java.util.stream.IntStream.range(0,3).map(i->apps.get(i).get("guiaId").asInt()).boxed().toList());
        assertEquals(List.of(100,100,50),java.util.stream.IntStream.range(0,3).map(i->apps.get(i).get("importeAplicado").asInt()).boxed().toList());
        assertEquals(250,recibo.get("importeTotalAplicado").asInt());assertEquals(0,recibo.get("creditoGenerado").asInt());
        assertEquals(50,deudaHttp(get("/api/clientes/deudores?size=100","seller.test",password).body(),c));
        // Seleccionada saldada: omitir aplicación cero y repartir a la deuda restante.
        var excedente=customer("POST","/api/cobranzas",cobro(c,a,"70.25").replace("\"monto\"","\"modoDistribucion\":\"GUIA\",\"monto\""),"admin.test","c3-saldada",true);
        assertEquals(201,excedente.statusCode(),excedente.body());var rem=json.readTree(excedente.body());
        assertEquals(1,rem.get("aplicaciones").size());assertEquals(d,rem.get("aplicaciones").get(0).get("guiaId").asInt());
        assertEquals(0,new java.math.BigDecimal("20.25").compareTo(rem.get("creditoGenerado").decimalValue()));
        var cuenta=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());
        assertEquals(0,cuenta.get("deudaPendienteTotal").asInt());assertEquals(0,new java.math.BigDecimal("20.25").compareTo(cuenta.get("creditoDisponible").decimalValue()));
        for(String ruta:List.of("/api/clientes/"+c+"/cobranzas","/api/clientes/"+c+"/credito","/api/clientes/"+c+"/credito/movimientos"))assertEquals(200,get(ruta,"seller.test",password).statusCode());
        int pago=rem.get("pagoId").asInt();
        assertEquals(201,customer("POST",rutaReversion(pago),MOTIVO_REV,"admin.test","c3-rev",true).statusCode());
        assertEquals(excedente.body(),customer("POST","/api/cobranzas",cobro(c,a,"70.25"),"admin.test","c3-saldada",true).body());
        cuenta=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());assertEquals(50,cuenta.get("deudaPendienteTotal").asInt());assertEquals(0,cuenta.get("creditoDisponible").asInt());
        assertEquals(50,deudaHttp(get("/api/clientes/deudores?size=100","seller.test",password).body(),c));
        int vacio=crearClienteBusqueda("C3 FIFO exceso",null,"c3-fifo-cliente");guiaCobro(vacio,"910121");
        var fifo=customer("POST","/api/cobranzas",fifo(vacio,"150.01"),"seller.test","c3-fifo-exceso",true);
        assertEquals(201,fifo.statusCode());assertEquals(0,new java.math.BigDecimal("50.01").compareTo(json.readTree(fifo.body()).get("creditoGenerado").decimalValue()));
        for(String monto:List.of("1.001","0","-1"))assertEquals(400,customer("POST","/api/cobranzas",fifo(vacio,monto),"seller.test","c3-invalido",true).statusCode());
        assertEquals(409,customer("POST","/api/cobranzas",fifo(vacio,"150.02"),"seller.test","c3-fifo-exceso",true).statusCode());
    }
    @Test @Order(64) void cobranzaCreditoC3Inactivos() throws Exception {
        if(users().findByUsername("admin.test").isEmpty())bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
        int c=crearClienteBusqueda("C3 inactivo",null,"c3-inactivo");
        int g=guiaCobro(c,"910140");ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+c);
        var parcial=customer("POST","/api/cobranzas",cobro(c,g,"30"),"seller.test","c3-inactivo-parcial",true);
        assertEquals(201,parcial.statusCode(),parcial.body());assertEquals(70,json.readTree(parcial.body()).get("saldoPendiente").asInt());
        var exceso=customer("POST","/api/cobranzas",fifo(c,"100"),"seller.test","c3-inactivo-exceso",true);
        assertEquals(201,exceso.statusCode(),exceso.body());var recibo=json.readTree(exceso.body());
        assertEquals(70,recibo.get("importeTotalAplicado").asInt());assertEquals(30,recibo.get("creditoGenerado").asInt());
        var tablas=List.of("operacion","cobranza","pago","aplicacion_pago","historial_cambio");
        var antes=new ArrayList<Integer>();for(String t:tablas)antes.add(scalar("SELECT COUNT(*) FROM dbo."+t));
        for(String body:List.of(fifo(c,"10"),cobro(c,g,"10")))
            assertEquals(403,customer("POST","/api/cobranzas",body,"seller.test","c3-inactivo-denegado",true).statusCode());
        for(int i=0;i<tablas.size();i++)assertEquals(antes.get(i),scalar("SELECT COUNT(*) FROM dbo."+tablas.get(i)));
        // Replay se resuelve antes de aplicar la política al estado actual sin deuda.
        assertEquals(30,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
        assertEquals(exceso.body(),customer("POST","/api/cobranzas",fifo(c,"100.00"),"seller.test","c3-inactivo-exceso",true).body());
        var admin=customer("POST","/api/cobranzas",fifo(c,"10"),"admin.test","c3-inactivo-denegado",true);
        assertEquals(201,admin.statusCode(),admin.body());assertEquals(0,json.readTree(admin.body()).get("aplicaciones").size());
        assertEquals(40,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
        // Nueva guía sigue rechazada para ambos roles; el permiso de cobrar no reactiva al cliente.
        String nueva="{\"clienteId\":"+c+",\"numeroGuia\":\"910141\",\"fechaEntrega\":\"2026-01-01\",\"cantidadDocenas\":2,\"importeTotal\":100}";
        for(String actor:List.of("seller.test","admin.test"))assertEquals(409,customer("POST","/api/guias",nueva,actor,"c3-inactivo-guia",true).statusCode());
        int exacto=crearClienteBusqueda("C3 inactivo exacto",null,"c3-inactivo-exacto");int e=guiaCobro(exacto,"910142");
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+exacto);
        var pago=customer("POST","/api/cobranzas",cobro(exacto,e,"100"),"seller.test","c3-inactivo-exacto-pago",true);
        assertEquals(201,pago.statusCode());assertEquals(1,json.readTree(pago.body()).get("versionContrato").asInt());
        assertEquals(0,getJsonGuia("/api/guias/"+e).get("saldoPendiente").asInt());
        int vacio=crearClienteBusqueda("C3 inactivo sin guías",null,"c3-inactivo-vacio");ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+vacio);
        assertEquals(403,customer("POST","/api/cobranzas",fifo(vacio,"5"),"seller.test","c3-inactivo-vacio-v",true).statusCode());
        assertEquals(201,customer("POST","/api/cobranzas",fifo(vacio,"5"),"admin.test","c3-inactivo-vacio-a",true).statusCode());
        assertEquals(5,json.readTree(get("/api/clientes/"+vacio+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
        var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
        assertEquals(0,pool.getActiveConnections());assertEquals(0,pool.getThreadsAwaitingConnection());
    }
    @Test @Order(63) void cobranzaCreditoC3RollbackSinAplicaciones() throws Exception {
        if(users().findByUsername("admin.test").isEmpty())bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
        int c=crearClienteBusqueda("C3 rollback",null,"c3-rollback-cliente");
        for(String tabla:List.of("historial_cambio","operacion")) {
            var creditoAntes=json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").decimalValue();
            var tablas=List.of("operacion","cobranza","pago","aplicacion_pago","historial_cambio");
            var antes=new ArrayList<Integer>();for(String t:tablas)antes.add(scalar("SELECT COUNT(*) FROM dbo."+t));
            String check=tabla.equals("historial_cambio")?"pago_id IS NULL":"tipo<>'REGISTRAR_COBRANZA' OR recibo_json='{}'";
            ejecutarSql("ALTER TABLE dbo."+tabla+" WITH NOCHECK ADD CONSTRAINT ck_c3_failure CHECK("+check+")");
            try {
                assertEquals(500,customer("POST","/api/cobranzas",fifo(c,"1.25"),"seller.test","c3-rollback-"+tabla,true).statusCode());
                for(int i=0;i<tablas.size();i++)assertEquals(antes.get(i),scalar("SELECT COUNT(*) FROM dbo."+tablas.get(i)));
                assertEquals(0,creditoAntes.compareTo(json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").decimalValue()));
            } finally {ejecutarSql("ALTER TABLE dbo."+tabla+" DROP CONSTRAINT ck_c3_failure");}
            var ok=customer("POST","/api/cobranzas",fifo(c,"1.25"),"seller.test","c3-rollback-"+tabla,true);
            assertEquals(201,ok.statusCode());assertEquals(0,json.readTree(ok.body()).get("aplicaciones").size());
        }
        var pagos=json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body());
        int pago=pagos.get("content").get(0).get("pagoId").asInt();
        var rev=customer("POST",rutaReversion(pago),MOTIVO_REV,"admin.test","c3-rev-vacio",true);
        assertEquals(201,rev.statusCode(),rev.body());assertEquals(0,json.readTree(rev.body()).get("aplicaciones").size());
        var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
        assertEquals(0,pool.getActiveConnections());assertEquals(0,pool.getThreadsAwaitingConnection());
    }
    @Test @Order(62) void cobranzaCreditoC3Carrera() throws Exception {
        Files.writeString(Path.of("target/c3-replay-diagnostico.txt"),"");
        var csrf=context.getBean(org.springframework.security.web.SecurityFilterChain.class).getFilters().stream()
            .filter(f->f instanceof org.springframework.security.web.csrf.CsrfFilter)
            .map(f->(org.springframework.security.web.csrf.CsrfFilter)f).findFirst().orElseThrow();
        var handler=(org.springframework.security.web.csrf.CsrfTokenRequestHandler)org.springframework.test.util.ReflectionTestUtils.getField(csrf,"requestHandler");
        var denied=(org.springframework.security.web.access.AccessDeniedHandler)org.springframework.test.util.ReflectionTestUtils.getField(csrf,"accessDeniedHandler");
        csrf.setRequestHandler(new org.springframework.security.web.csrf.CsrfTokenRequestHandler() {
            public void handle(jakarta.servlet.http.HttpServletRequest r,jakarta.servlet.http.HttpServletResponse s,java.util.function.Supplier<org.springframework.security.web.csrf.CsrfToken> t) {handler.handle(r,s,t);}
            public String resolveCsrfTokenValue(jakarta.servlet.http.HttpServletRequest r,org.springframework.security.web.csrf.CsrfToken t) {
                String actual=handler.resolveCsrfTokenValue(r,t);
                if(r.getHeader("X-C3-Diagnostico")!=null) {
                    boolean cookie=r.getCookies()!=null && Arrays.stream(r.getCookies()).anyMatch(c->c.getName().equals("XSRF-TOKEN"));
                    diagnosticoReplay("header="+(r.getHeader(t.getHeaderName())!=null)+" cookie="+cookie+" contextoCoincide="+Objects.equals(actual,t.getToken()));
                }
                return actual;
            }
        });
        csrf.setAccessDeniedHandler((r,s,e)->{if(r.getHeader("X-C3-Diagnostico")!=null)diagnosticoReplay("origen=CSRF excepcion="+e.getClass().getSimpleName()+" controlador=false servicio=false");denied.handle(r,s,e);});
        context.addApplicationListener(event->{if(event instanceof org.springframework.security.authorization.event.AuthorizationDeniedEvent<?>)diagnosticoReplay("evento=AuthorizationDeniedEvent");});
        try {
        if(users().findByUsername("admin.test").isEmpty())bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
        carreraCobranzaCreditoC3(false);
        carreraCobranzaCreditoC3(true);
        } finally {csrf.setRequestHandler(handler);csrf.setAccessDeniedHandler(denied);}
    }
    private void diagnosticoReplay(String marcador) {
        try {Files.writeString(Path.of("target/c3-replay-diagnostico.txt"),marcador+"\n",StandardOpenOption.APPEND);}
        catch(java.io.IOException e) {throw new java.io.UncheckedIOException(e);}
    }
    private void carreraCobranzaCreditoC3(boolean inactivo) throws Exception {
        int c=crearClienteBusqueda("C3 carrera "+inactivo,null,"c3-race-cliente-"+inactivo),g=guiaCobro(c,inactivo?"910131":"910130");
        if(inactivo)ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+c);
        var httpA=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        var httpB=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        var a=ownCsrf(httpA,customerRequest("POST","/api/cobranzas",cobro(c,g,"150"),"seller.test","c3-race-a-"+inactivo,true));
        var b=ownCsrf(httpB,customerRequest("POST","/api/cobranzas",fifo(c,"150"),inactivo?"seller.test":"admin.test","c3-race-b-"+inactivo,true));
        // Sincronizar antes de cualquier transacción SQL, nunca retener una
        // reserva de operación esperando que la otra transacción avance.
        var proxy=(org.springframework.aop.framework.Advised)context.getBean(com.lionsun.cobranzas.service.PagoService.class);
        var entradas=new java.util.concurrent.CountDownLatch(2);
        var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor((org.aopalliance.intercept.MethodInterceptor)inv->{
            if(inv.getMethod().getName().equals("registrar")) {
                diagnosticoReplay("servicio=true controlador="+StackWalker.getInstance().walk(frames->frames.anyMatch(f->f.getClassName().equals("com.lionsun.cobranzas.controller.CobranzaController") && f.getMethodName().equals("registrar"))));
                assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
                entradas.countDown();if(!entradas.await(10,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("No llegaron ambos comandos al servicio");
            }
            return inv.proceed();
        });
        proxy.addAdvisor(0,advisor);
        try {
            var fa=httpA.sendAsync(a,HttpResponse.BodyHandlers.ofString());var fb=httpB.sendAsync(b,HttpResponse.BodyHandlers.ofString());
            var ra=fa.get(30,java.util.concurrent.TimeUnit.SECONDS);var rb=fb.get(30,java.util.concurrent.TimeUnit.SECONDS);
            Files.writeString(Path.of("target/c3-carrera-"+inactivo+".txt"),"A="+ra.statusCode()+"\nB="+rb.statusCode());
            assertEquals(inactivo?List.of(201,403):List.of(201,201),List.of(ra.statusCode(),rb.statusCode()).stream().sorted().toList(),ra.body()+rb.body());
            assertEquals(100,scalar("SELECT SUM(monto_aplicado) FROM dbo.aplicacion_pago WHERE venta_id="+g));
            assertEquals(inactivo?1:2,scalar("SELECT COUNT(*) FROM dbo.pago p JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id="+c));
            assertEquals(inactivo?50:200,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
            assertEquals(0,getJsonGuia("/api/guias/"+g).get("saldoPendiente").asInt());
            var original=ra.statusCode()==201?a:b;
            var httpReplay=ra.statusCode()==201?httpA:httpB;
            // La petición anterior no garantiza conservar cookie CSRF. Renovar
            // el contexto con el MISMO cliente, sin cambiar identidad/clave/body.
            var replayRequest=HttpRequest.newBuilder(ownCsrf(httpReplay,original),(n,v)->true).header("X-C3-Diagnostico","replay").build();
            assertTrue(original.headers().firstValue("Cookie").equals(replayRequest.headers().firstValue("Cookie")),"Misma identidad en replay");
            assertEquals(original.headers().firstValue("Idempotency-Key"),replayRequest.headers().firstValue("Idempotency-Key"));
            assertTrue(original.bodyPublisher().orElseThrow()==replayRequest.bodyPublisher().orElseThrow(),"Mismo payload en replay");
            var replay=httpReplay.send(replayRequest,HttpResponse.BodyHandlers.ofString());
            diagnosticoReplay("replayHttp="+replay.statusCode()+" pagos="+scalar("SELECT COUNT(*) FROM dbo.pago p JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id="+c));
            assertEquals(ra.statusCode()==201?ra.body():rb.body(),replay.body());
            assertEquals(201,replay.statusCode());
            assertEquals(inactivo?1:2,scalar("SELECT COUNT(*) FROM dbo.pago p JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id="+c));
            assertEquals(100,scalar("SELECT SUM(monto_aplicado) FROM dbo.aplicacion_pago WHERE venta_id="+g));
            assertEquals(inactivo?1:2,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.pago p ON p.id=h.pago_id JOIN dbo.cobranza c ON c.id=p.cobranza_id WHERE c.cliente_id="+c));
            if(inactivo) {
                String perdedora=ra.statusCode()==403?"c3-race-a-true":"c3-race-b-true";
                assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia='"+perdedora+"'"));
            }
            var pool=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
            assertEquals(0,pool.getActiveConnections());assertEquals(0,pool.getThreadsAwaitingConnection());
        } finally {proxy.removeAdvisor(advisor);}
    }
    @Test @Order(26) void cobranzaSimpleAtomica() throws Exception {
        int cliente=crearClienteBusqueda("Cliente cobros",null,"cobro-cliente");
        int id=guiaCobro(cliente,"820001");String body=cobro(cliente,id,"40.00");
        assertEquals(403,customer("POST","/api/cobranzas",body,"seller.test","cobro-csrf",false).statusCode());
        assertEquals(400,customer("POST","/api/cobranzas",body,"seller.test",null,true).statusCode());
        var inactive=customerRequest("POST","/api/cobranzas",body,"inactive.test","cobro-inactive",true);
        assertEquals(401,client.send(inactive,HttpResponse.BodyHandlers.ofString()).statusCode());
        for(String monto:List.of("0","-1","1.001","100000000000000000.00"))
            assertEquals(400,customer("POST","/api/cobranzas",cobro(cliente,id,monto),"seller.test","invalid-money",true).statusCode());
        assertEquals(400,customer("POST","/api/cobranzas",body.replace("2026-01-02","2999-01-01"),"seller.test","future",true).statusCode());
        // Los excedentes se verifican en C3; aquí se conserva el escenario histórico parcial.
        int otro=crearClienteBusqueda("Otro cobros",null,"cobro-otro");
        assertEquals(409,customer("POST","/api/cobranzas",cobro(otro,id,"40"),"seller.test","wrong-client",true).statusCode());
        // Se permite cobrar deuda de un cliente inactivo.
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+cliente);
        var parcial=customer("POST","/api/cobranzas",body,"seller.test","cobro-parcial",true);
        assertEquals(201,parcial.statusCode(),parcial.body());
        var recibo=json.readTree(parcial.body());assertEquals(60,recibo.get("saldoPendiente").asInt());
        assertEquals(parcial.body(),customer("POST","/api/cobranzas",cobro(cliente,id,"40.0"),"seller.test","cobro-parcial",true).body());
        assertEquals(409,customer("POST","/api/cobranzas",cobro(cliente,id,"41"),"seller.test","cobro-parcial",true).statusCode());
        for(String ruta:List.of("/api/guias/"+id,"/api/guias?numero=820001","/api/clientes/"+cliente+"/guias")) {
            var vista=json.readTree(get(ruta,"seller.test",password).body());if(ruta.contains("clientes"))vista=vista.get("content").get(0);
            assertEquals(60,vista.get("saldoPendiente").asInt());assertEquals(100,vista.get("importeVigente").asInt());assertEquals(1,vista.get("version").asInt());
        }
        for(String actor:List.of("seller.test","admin.test")) {
            if(actor.equals("seller.test"))assertEquals(409,customer("PATCH","/api/guias/"+id+"/importe",importeRequest(1,"150"),actor,"blocked-money-"+actor,true).statusCode());
            assertEquals(409,customer("PATCH","/api/guias/"+id,"{\"version\":1,\"motivo\":\"Cambio\",\"observaciones\":\"Texto\"}",actor,"blocked-basic-"+actor,true).statusCode());
        }
        var exacto=customer("POST","/api/cobranzas",cobro(cliente,id,"60"),"admin.test","cobro-exacto",true);
        assertEquals(201,exacto.statusCode(),exacto.body());assertEquals(0,json.readTree(exacto.body()).get("saldoPendiente").asInt());
        assertEquals(parcial.body(),customer("POST","/api/cobranzas",body,"seller.test","cobro-parcial",true).body());
        assertEquals(2,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago WHERE venta_id="+id));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.ajuste WHERE venta_id="+id));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio h JOIN dbo.operacion o ON o.id=h.operacion_id WHERE h.pago_id="+recibo.get("pagoId").asInt()+" AND o.actor_id="+users().findByUsername("seller.test").orElseThrow().getId()));
        // Fallos posteriores a cada etapa deben revertir todos los efectos y la clave.
        ejecutarSql("UPDATE dbo.cliente SET activo=1 WHERE id="+cliente);
        int rollback=guiaCobro(cliente,"820002");
        for(String table:List.of("aplicacion_pago","historial_cambio","operacion")) {
            var before=getJsonGuia("/api/guias/"+rollback);
            var tablas=List.of("operacion","cobranza","pago","aplicacion_pago","historial_cambio");
            var counts=new ArrayList<Integer>();for(String t:tablas)counts.add(scalar("SELECT COUNT(*) FROM dbo."+t));
            String check=switch(table){case "aplicacion_pago"->"venta_id<>"+rollback;case "historial_cambio"->"pago_id IS NULL";default->"tipo<>'REGISTRAR_COBRANZA' OR recibo_json='{}'";};
            ejecutarSql("ALTER TABLE dbo."+table+" WITH NOCHECK ADD CONSTRAINT ck_f41_failure CHECK("+check+")");
            try {
                assertEquals(500,customer("POST","/api/cobranzas",cobro(cliente,rollback,"20"),"seller.test","rollback-"+table,true).statusCode());
                for(int n=0;n<tablas.size();n++)assertEquals(counts.get(n),scalar("SELECT COUNT(*) FROM dbo."+tablas.get(n)));
                assertEquals(before,getJsonGuia("/api/guias/"+rollback));
            } finally {ejecutarSql("ALTER TABLE dbo."+table+" DROP CONSTRAINT ck_f41_failure");}
        }
        assertEquals(201,customer("POST","/api/cobranzas",cobro(cliente,rollback,"20"),"seller.test","rollback-operacion",true).statusCode());
        // CHECK, FK y unicidades reales; ninguna modificación del esquema fuera del contenedor.
        try(var c=connection();var st=c.createStatement()) {
            for(String update:List.of("UPDATE dbo.pago SET monto=0","UPDATE dbo.pago SET metodo='OTRO'","UPDATE dbo.pago SET cobranza_id=-1","UPDATE dbo.aplicacion_pago SET monto_aplicado=0","UPDATE dbo.aplicacion_pago SET secuencia=0","UPDATE dbo.aplicacion_pago SET venta_id=-1"))
                assertThrows(SQLException.class,()->st.executeUpdate(update));
            assertThrows(SQLException.class,()->st.executeUpdate("UPDATE dbo.pago SET codigo_unico='duplicado'"));
        }
    }
    @Test @Order(27) void carrerasCobranzaYCorrecciones() throws Exception {
        int cliente=crearClienteBusqueda("Carreras cobro",null,"cobro-carreras");
        int id=guiaCobro(cliente,"820010");
        var a=customerRequest("POST","/api/cobranzas",cobro(cliente,id,"70"),"seller.test","race-pay-a",true);
        var b=customerRequest("POST","/api/cobranzas",cobro(cliente,id,"70"),"admin.test","race-pay-b",true);
        var race=competing(a,b,"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+id);
        assertEquals(List.of(201,201),race.stream().map(HttpResponse::statusCode).sorted().toList());
        assertEquals(0,getJsonGuia("/api/guias/"+id).get("saldoPendiente").asInt());
        assertEquals(40,json.readTree(get("/api/clientes/"+cliente+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
        int misma=guiaCobro(cliente,"820011");
        a=customerRequest("POST","/api/cobranzas",cobro(cliente,misma,"30"),"seller.test","race-pay-same",true);
        race=competing(a,a,"SELECT id FROM dbo.operacion WITH (TABLOCKX,HOLDLOCK)");
        assertEquals(List.of(201,201),race.stream().map(HttpResponse::statusCode).toList());assertEquals(race.get(0).body(),race.get(1).body());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago WHERE venta_id="+misma));
        for(boolean monetaria:List.of(true,false)) {
            int guia=guiaCobro(cliente,monetaria?"820012":"820013");
            a=customerRequest("POST","/api/cobranzas",cobro(cliente,guia,"70"),"seller.test","pay-correction-"+guia,true);
            String path="/api/guias/"+guia+(monetaria?"/importe":"");
            String body=monetaria?importeRequest(0,"50"):"{\"version\":0,\"motivo\":\"Cambio\",\"observaciones\":\"Texto\"}";
            b=customerRequest("PATCH",path,body,"admin.test","correction-pay-"+guia,true);
            race=competing(a,b,"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+guia);
            var vista=getJsonGuia("/api/guias/"+guia);
            assertTrue(vista.get("saldoPendiente").asInt()>=0);
            assertEquals(201,race.get(0).statusCode());
            assertTrue(List.of(200,409).contains(race.get(1).statusCode()));
            assertEquals(409,customer("PATCH",path,body,"admin.test","stale-"+guia,true).statusCode());
        }
    }    @Test @Order(28) void lecturasRetienenBloqueoFrenteAPagos() throws Exception {
        int cliente=crearClienteBusqueda("Lectores cobro",null,"cobro-lectores");
        int id=guiaCobro(cliente,"820020");
        var repository=context.getBean(com.lionsun.guias.repository.VentaRepository.class);
        var aplicaciones=context.getBean(com.lionsun.cobranzas.repository.AplicacionPagoRepository.class);
        var jdbc=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        var transaction=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
        transaction.setReadOnly(true);
        for(int modo=0;modo<3;modo++) {
            final int lectura=modo;
            var request=customerRequest("POST","/api/cobranzas",cobro(cliente,id,"10"),"seller.test","pay-reader-"+modo,true);
            java.util.concurrent.CompletableFuture<HttpResponse<String>> escritura=transaction.execute(status->{
                var venta=switch(lectura) {
                    case 0 -> repository.findById(id).orElseThrow();
                    case 1 -> repository.findByNumeroGuia("820020").orElseThrow();
                    default -> repository.findByClienteId(cliente,org.springframework.data.domain.PageRequest.of(0,20)).getContent().get(0);
                };
                assertEquals(lectura,venta.getVersion());
                int spid=jdbc.queryForObject("SELECT @@SPID",Integer.class);
                var future=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
                try {
                    boolean esperando=false;
                    long limite=System.nanoTime()+java.time.Duration.ofSeconds(10).toNanos();
                    while(System.nanoTime()<limite && !future.isDone()) {
                        if(scalar("SELECT COUNT(*) FROM sys.dm_exec_requests WHERE blocking_session_id="+spid+" AND wait_type LIKE 'LCK%'")>0) {esperando=true;break;}
                        Thread.sleep(50);
                    }
                    assertTrue(esperando,"Lectura debe retener lock frente a pago, modo="+lectura);
                    var totales=aplicaciones.totalesPorVentas(List.of(id));
                    if(lectura==0)assertTrue(totales.isEmpty());else assertEquals(lectura*10,totales.get(0).getMonto().intValueExact());
                    assertFalse(future.isDone());return future;
                } catch(Exception e) {throw new RuntimeException(e);}
            });
            var response=escritura.get(20,java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(201,response.statusCode(),response.body());
            var vista=getJsonGuia("/api/guias/"+id);
            assertEquals(modo+1,vista.get("version").asInt());assertEquals(100-(modo+1)*10,vista.get("saldoPendiente").asInt());
        }
    }    private String fifo(int cliente,String monto) {
        return "{\"clienteId\":"+cliente+",\"monto\":"+monto+",\"modoDistribucion\":\"FIFO\",\"metodoPago\":\"EFECTIVO\",\"fechaPago\":\"2026-01-02\"}";
    }
    @Test @Order(29) void fifoDistribuyeYRevierteAtomicamente() throws Exception {
        int cliente=crearClienteBusqueda("FIFO orden",null,"fifo-cliente");
        int nueva=guiaCobro(cliente,"830001"), antigua=guiaCobro(cliente,"830002"), empate=guiaCobro(cliente,"830003");
        assertEquals(200,customer("PATCH","/api/guias/"+nueva,"{\"version\":0,\"motivo\":\"Fecha entrega\",\"fechaEntrega\":\"2026-02-01\"}","seller.test","fifo-fecha",true).statusCode());
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+cliente);
        // Fallar en la segunda aplicacion debe deshacer tambien la primera y todas las versiones.
        var tablas=List.of("operacion","cobranza","pago","aplicacion_pago","historial_cambio");
        for(String fallo:List.of("aplicacion_pago","historial_cambio","operacion")) {
            var counts=new ArrayList<Integer>();for(String t:tablas)counts.add(scalar("SELECT COUNT(*) FROM dbo."+t));
            var versiones=List.of(getJsonGuia("/api/guias/"+nueva),getJsonGuia("/api/guias/"+antigua),getJsonGuia("/api/guias/"+empate));
            String check=switch(fallo){case "aplicacion_pago"->"venta_id<>"+empate;case "historial_cambio"->"pago_id IS NULL";default->"tipo<>'REGISTRAR_COBRANZA' OR recibo_json='{}'";};
            ejecutarSql("ALTER TABLE dbo."+fallo+" WITH NOCHECK ADD CONSTRAINT ck_fifo_failure CHECK("+check+")");
            try {
                assertEquals(500,customer("POST","/api/cobranzas",fifo(cliente,"250"),"seller.test","fifo-retry-"+fallo,true).statusCode());
                for(int n=0;n<tablas.size();n++)assertEquals(counts.get(n),scalar("SELECT COUNT(*) FROM dbo."+tablas.get(n)));
                assertEquals(versiones,List.of(getJsonGuia("/api/guias/"+nueva),getJsonGuia("/api/guias/"+antigua),getJsonGuia("/api/guias/"+empate)));
            } finally {ejecutarSql("ALTER TABLE dbo."+fallo+" DROP CONSTRAINT ck_fifo_failure");}
        }
        // El exceso ya es válido en C3; no consumir estas guías antes del escenario histórico.
        assertEquals(400,customer("POST","/api/cobranzas",fifo(cliente,"1").replace("\"modoDistribucion\"","\"guiaId\":"+nueva+",\"modoDistribucion\""),"seller.test","fifo-ambiguous",true).statusCode());
        var response=customer("POST","/api/cobranzas",fifo(cliente,"250"),"seller.test","fifo-retry-operacion",true);
        assertEquals(201,response.statusCode(),response.body());
        var recibo=json.readTree(response.body());var apps=recibo.get("aplicaciones");assertEquals(3,apps.size());
        assertEquals(List.of(antigua,empate,nueva),java.util.stream.IntStream.range(0,3).map(n->apps.get(n).get("guiaId").asInt()).boxed().toList());
        assertEquals(List.of(100,100,50),java.util.stream.IntStream.range(0,3).map(n->apps.get(n).get("importeAplicado").asInt()).boxed().toList());
        int pago=recibo.get("pagoId").asInt();assertEquals(250,scalar("SELECT SUM(monto_aplicado) FROM dbo.aplicacion_pago WHERE pago_id="+pago));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.pago WHERE id="+pago));
        assertEquals(0,getJsonGuia("/api/guias/"+antigua).get("saldoPendiente").asInt());
        assertEquals(50,json.readTree(get("/api/guias?numero=830001","seller.test",password).body()).get("saldoPendiente").asInt());
        var lista=json.readTree(get("/api/clientes/"+cliente+"/guias","seller.test",password).body()).get("content");
        assertEquals(50,java.util.stream.IntStream.range(0,lista.size()).map(n->lista.get(n).get("saldoPendiente").asInt()).sum());
        assertEquals(2,getJsonGuia("/api/guias/"+nueva).get("version").asInt());
        assertEquals(1,getJsonGuia("/api/guias/"+antigua).get("version").asInt());
        assertEquals(409,customer("PATCH","/api/guias/"+antigua+"/importe",importeRequest(1,"110"),"seller.test","fifo-history",true).statusCode());
        var ultimo=customer("POST","/api/cobranzas",fifo(cliente,"50"),"admin.test","fifo-resto",true);
        assertEquals(201,ultimo.statusCode());assertEquals(1,json.readTree(ultimo.body()).get("aplicaciones").size());
        assertEquals(nueva,json.readTree(ultimo.body()).get("aplicaciones").get(0).get("guiaId").asInt());
        assertEquals(response.body(),customer("POST","/api/cobranzas",fifo(cliente,"250.0"),"seller.test","fifo-retry-operacion",true).body());
        assertEquals(409,customer("POST","/api/cobranzas",fifo(cliente,"249"),"seller.test","fifo-retry-operacion",true).statusCode());
        assertEquals(403,customer("POST","/api/cobranzas",fifo(cliente,"1"),"seller.test","fifo-sin-saldo",true).statusCode());
        int vacio=crearClienteBusqueda("FIFO vacio",null,"fifo-vacio");
        var credito=customer("POST","/api/cobranzas",fifo(vacio,"1"),"seller.test","fifo-vacio-pago",true);
        assertEquals(201,credito.statusCode());assertEquals(1,json.readTree(credito.body()).get("creditoGenerado").asInt());
    }
    @Test @Order(30) void fifoConcurrencia() throws Exception {
        int cliente=crearClienteBusqueda("FIFO carreras",null,"fifo-race-cliente");
        int a=guiaCobro(cliente,"830010"),b=guiaCobro(cliente,"830011");
        var one=customerRequest("POST","/api/cobranzas",fifo(cliente,"150"),"seller.test","fifo-race-a",true);
        var two=customerRequest("POST","/api/cobranzas",fifo(cliente,"150"),"admin.test","fifo-race-b",true);
        var race=competing(one,two,"SELECT id FROM dbo.cliente WITH (UPDLOCK,HOLDLOCK) WHERE id="+cliente);
        assertEquals(List.of(201,201),race.stream().map(HttpResponse::statusCode).sorted().toList());
        assertEquals(0,getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt());assertEquals(0,getJsonGuia("/api/guias/"+b).get("saldoPendiente").asInt());
        assertEquals(100,json.readTree(get("/api/clientes/"+cliente+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
        // Un segundo pago suficiente debe recalcular y omitir la primera guia ya liquidada.
        one=customerRequest("POST","/api/cobranzas",fifo(cliente,"30"),"seller.test","fifo-race-c",true);
        two=customerRequest("POST","/api/cobranzas",fifo(cliente,"20"),"admin.test","fifo-race-d",true);
        race=competing(one,two,"SELECT id FROM dbo.cliente WITH (UPDLOCK,HOLDLOCK) WHERE id="+cliente);
        assertEquals(List.of(201,201),race.stream().map(HttpResponse::statusCode).toList());
        for(var respuesta:race){var apps=json.readTree(respuesta.body()).get("aplicaciones");assertEquals(0,apps.size());}
        int otro=crearClienteBusqueda("FIFO correccion",null,"fifo-corr-cliente");
        int x=guiaCobro(otro,"830012"),y=guiaCobro(otro,"830013");
        one=customerRequest("POST","/api/cobranzas",fifo(otro,"150"),"seller.test","fifo-corr-pago",true);
        two=customerRequest("PATCH","/api/guias/"+x+"/importe",importeRequest(0,"20"),"admin.test","fifo-corr-importe",true);
        race=competing(one,two,"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+x);
        assertEquals(201,race.get(0).statusCode());assertTrue(List.of(200,409).contains(race.get(1).statusCode()));
        assertTrue(getJsonGuia("/api/guias/"+x).get("saldoPendiente").asInt()>=0);assertTrue(getJsonGuia("/api/guias/"+y).get("saldoPendiente").asInt()>=0);
    }    @Test @Order(31) void fifoContraCorreccionFecha() throws Exception {
        int cliente=crearClienteBusqueda("FIFO fecha carrera",null,"fifo-fecha-cliente");
        int a=guiaCobro(cliente,"830020"),b=guiaCobro(cliente,"830021");
        var one=customerRequest("POST","/api/cobranzas",fifo(cliente,"100"),"seller.test","fifo-fecha-pago",true);
        var two=customerRequest("PATCH","/api/guias/"+a,"{\"version\":0,\"motivo\":\"Nueva entrega\",\"fechaEntrega\":\"2026-03-01\"}","admin.test","fifo-fecha-corr",true);
        var race=competing(one,two,"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+a);
        assertEquals(201,race.get(0).statusCode(),race.get(0).body());
        int aplicada=json.readTree(race.get(0).body()).get("aplicaciones").get(0).get("guiaId").asInt();
        if(race.get(1).statusCode()==200)assertEquals(b,aplicada);
        else {assertEquals(409,race.get(1).statusCode());assertEquals(a,aplicada);}
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago WHERE venta_id IN ("+a+","+b+")"));
    }    private void esperarBloqueo(int spid,java.util.concurrent.CompletableFuture<?> future) throws Exception {
        long limite=System.nanoTime()+java.time.Duration.ofSeconds(10).toNanos();
        while(System.nanoTime()<limite && !future.isDone()) {
            if(scalar("SELECT COUNT(*) FROM sys.dm_exec_requests WHERE blocking_session_id="+spid+" AND wait_type LIKE 'LCK%'")>0)return;
            Thread.sleep(50);
        }
        fail("No se observo bloqueo SQL contra sesion "+spid);
    }
    @Test @Order(32) void puertaCuentaEvitaCicloParcial() throws Exception {
        var clientes=context.getBean(com.lionsun.clientes.repository.ClienteRepository.class);
        var ventas=context.getBean(com.lionsun.guias.repository.VentaRepository.class);
        var guias=context.getBean(com.lionsun.guias.service.GuiaService.class);
        var jdbc=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        var tx=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));tx.setReadOnly(true);
        for(int modo=0;modo<3;modo++) {
            int cliente=crearClienteBusqueda("Puerta lector "+modo,null,"gate-client-"+modo);
            String numero=String.format("%06d",840000+modo*2);
            int a=guiaCobro(cliente,numero),b=guiaCobro(cliente,String.format("%06d",840001+modo*2));
            var request=customerRequest("POST","/api/cobranzas",fifo(cliente,"150"),"seller.test","gate-fifo-"+modo,true);
            final int lectura=modo;
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
            java.util.concurrent.CompletableFuture<HttpResponse<String>> writer;
            try {
                writer=tx.execute(status->{
                    clientes.bloquearCuentaLectura(cliente).orElseThrow();
                    // Intercalacion parcial: el lector YA retiene B y aun debe leer A.
                    ventas.findById(b).orElseThrow();
                    int spid=jdbc.queryForObject("SELECT @@SPID",Integer.class);
                    var future=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
                    try {esperarBloqueo(spid,future);}catch(Exception e){throw new RuntimeException(e);}
                    var vista=switch(lectura) {
                        case 0 -> guias.obtener(a);
                        case 1 -> guias.buscarPorNumero(numero);
                        default -> guias.listarPorCliente(cliente,0,20).content().stream().filter(g->g.id().equals(a)).findFirst().orElseThrow();
                    };
                    assertEquals(100,vista.saldoPendiente().intValueExact());assertEquals(0,vista.version());
                    assertFalse(future.isDone());return future;
                });
            } finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
            var pagado=writer.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(201,pagado.statusCode(),pagado.body());
            assertEquals(0,getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt());assertEquals(50,getJsonGuia("/api/guias/"+b).get("saldoPendiente").asInt());
            // Inversa: escritor con puerta X y solo A exclusivo; lectores no pueden retener B.
            for(String ruta:List.of("/api/guias/"+a,"/api/guias?numero="+numero,"/api/clientes/"+cliente+"/guias")) {
                try(var c=connection();var st=c.createStatement()) {
                    c.setAutoCommit(false);st.execute("SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK,ROWLOCK) WHERE id="+cliente);
                    st.execute("UPDATE dbo.venta SET version=version+1 WHERE id="+a);
                    int spid;try(var rs=st.executeQuery("SELECT @@SPID")){rs.next();spid=rs.getInt(1);}
                    var read=client.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).header("Cookie",cookieSesion("seller.test",password)).GET().build(),HttpResponse.BodyHandlers.ofString());
                    try {esperarBloqueo(spid,read);st.execute("SELECT id FROM dbo.venta WITH (XLOCK,HOLDLOCK,ROWLOCK) WHERE id="+b);}
                    finally {c.rollback();}
                    var response=read.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,response.statusCode(),response.body());
                    var vista=json.readTree(response.body());if(ruta.contains("clientes"))vista=vista.get("content").get(1);
                    assertEquals(a,vista.get("id").asInt());assertEquals(1,vista.get("version").asInt());assertEquals(0,vista.get("saldoPendiente").asInt());
                }
            }
        }
    }
    @Test @Order(33) void pagoDirectoYFifoCompartenPuerta() throws Exception {
        int cliente=crearClienteBusqueda("Puerta mixto",null,"gate-mixed-client");
        int a=guiaCobro(cliente,"840010"),b=guiaCobro(cliente,"840011");
        var one=customerRequest("POST","/api/cobranzas",cobro(cliente,a,"70"),"seller.test","gate-direct",true);
        var two=customerRequest("POST","/api/cobranzas",fifo(cliente,"150"),"admin.test","gate-mixed-fifo",true);
        var race=competing(one,two,"SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK) WHERE id="+cliente);
        assertEquals(List.of(201,201),race.stream().map(HttpResponse::statusCode).sorted().toList());
        assertEquals(0,getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt());assertEquals(0,getJsonGuia("/api/guias/"+b).get("saldoPendiente").asInt());
        assertEquals(20,json.readTree(get("/api/clientes/"+cliente+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
    }    private String manual(int cliente,String monto,String aplicaciones) {
        return "{\"clienteId\":"+cliente+",\"monto\":"+monto+",\"metodoPago\":\"PLIN\",\"fechaPago\":\"2026-01-02\",\"modoDistribucion\":\"MANUAL\",\"aplicaciones\":"+aplicaciones+"}";
    }
    private String destino(int guia,String monto) {return "{\"guiaId\":"+guia+",\"monto\":"+monto+"}";}
    @Test @Order(34) void manualRespetaSeleccionEIdempotencia() throws Exception {
        int cliente=crearClienteBusqueda("Manual seleccion",null,"manual-client");
        int a=guiaCobro(cliente,"850001"),omitida=guiaCobro(cliente,"850002"),c=guiaCobro(cliente,"850003");
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+cliente);
        String cuerpo=manual(cliente,"80","["+destino(c,"50")+","+destino(a,"30")+"]");
        assertEquals(403,customer("POST","/api/cobranzas",cuerpo,"seller.test","manual-csrf",false).statusCode());
        var response=customer("POST","/api/cobranzas",cuerpo,"seller.test","manual-ok",true);
        assertEquals(201,response.statusCode(),response.body());var recibo=json.readTree(response.body());assertEquals(3,recibo.get("versionContrato").asInt());
        var apps=recibo.get("aplicaciones");assertEquals(2,apps.size());assertEquals(a,apps.get(0).get("guiaId").asInt());assertEquals(30,apps.get(0).get("importeAplicado").asInt());
        assertEquals(c,apps.get(1).get("guiaId").asInt());assertEquals(50,apps.get(1).get("importeAplicado").asInt());
        int cob=recibo.get("cobranzaId").asInt(),pago=recibo.get("pagoId").asInt();
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.pago WHERE cobranza_id="+cob));assertEquals(80,scalar("SELECT SUM(monto_aplicado) FROM dbo.aplicacion_pago WHERE pago_id="+pago));
        assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago WHERE venta_id="+omitida));
        assertEquals(0,getJsonGuia("/api/guias/"+omitida).get("version").asInt());
        assertEquals(100,getJsonGuia("/api/guias/"+omitida).get("saldoPendiente").asInt());
        assertEquals(70,getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt());
        assertEquals(50,json.readTree(get("/api/guias?numero=850003","seller.test",password).body()).get("saldoPendiente").asInt());
        var list=json.readTree(get("/api/clientes/"+cliente+"/guias","seller.test",password).body()).get("content");assertEquals(220,java.util.stream.IntStream.range(0,list.size()).map(n->list.get(n).get("saldoPendiente").asInt()).sum());
        assertEquals(201,customer("POST","/api/cobranzas",manual(cliente,"10","["+destino(c,"10")+"]"),"admin.test","manual-one",true).statusCode());
        int ops=scalar("SELECT COUNT(*) FROM dbo.operacion"),pagos=scalar("SELECT COUNT(*) FROM dbo.pago"),aplicaciones=scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago");
        var replay=customer("POST","/api/cobranzas",manual(cliente,"80.00","["+destino(a,"30.00")+","+destino(c,"50.0")+"]"),"seller.test","manual-ok",true);
        assertEquals(201,replay.statusCode());assertEquals(response.body(),replay.body());
        assertEquals(ops,scalar("SELECT COUNT(*) FROM dbo.operacion"));assertEquals(pagos,scalar("SELECT COUNT(*) FROM dbo.pago"));assertEquals(aplicaciones,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago"));
        assertEquals(409,customer("POST","/api/cobranzas",manual(cliente,"80","["+destino(a,"31")+","+destino(c,"49")+"]"),"seller.test","manual-ok",true).statusCode());
        assertEquals(409,customer("PATCH","/api/guias/"+a+"/importe",importeRequest(1,"110"),"seller.test","manual-history",true).statusCode());
        int otro=crearClienteBusqueda("Manual otro",null,"manual-other");int ajena=guiaCobro(otro,"850004");
        for(String lista:List.of("null","[]","[null]","["+destino(a,"5")+","+destino(a,"5")+"]","["+destino(a,"9")+"]","["+destino(a,"0")+"]","["+destino(a,"-1")+"]","["+destino(a,"10.001")+"]","["+destino(a,"100000000000000000.00")+"]"))
            assertEquals(400,customer("POST","/api/cobranzas",manual(cliente,"10",lista),"seller.test","manual-invalid",true).statusCode());
        assertEquals(404,customer("POST","/api/cobranzas",manual(cliente,"10","["+destino(2147483647,"10")+"]"),"seller.test","manual-missing",true).statusCode());
        assertEquals(409,customer("POST","/api/cobranzas",manual(cliente,"10","["+destino(ajena,"10")+"]"),"seller.test","manual-wrong",true).statusCode());
        assertEquals(409,customer("POST","/api/cobranzas",manual(cliente,"71","["+destino(a,"71")+"]"),"seller.test","manual-over",true).statusCode());
        assertEquals(ops+2,scalar("SELECT COUNT(*) FROM dbo.operacion")); // cliente y guia ajenos; comandos rechazados no reservan claves.
    }
    @Test @Order(35) void manualRollbackCompleto() throws Exception {
        int cliente=crearClienteBusqueda("Manual rollback",null,"manual-rollback-client");int a=guiaCobro(cliente,"850010"),b=guiaCobro(cliente,"850011");
        String cuerpo=manual(cliente,"80","["+destino(b,"50")+","+destino(a,"30")+"]");
        for(String fallo:List.of("aplicacion_pago","historial_cambio","operacion")) {
            var tablas=List.of("operacion","cobranza","pago","aplicacion_pago","historial_cambio");var counts=new ArrayList<Integer>();for(String t:tablas)counts.add(scalar("SELECT COUNT(*) FROM dbo."+t));
            var antes=List.of(getJsonGuia("/api/guias/"+a),getJsonGuia("/api/guias/"+b));
            String check=switch(fallo){case "aplicacion_pago"->"venta_id<>"+b;case "historial_cambio"->"pago_id IS NULL";default->"tipo<>'REGISTRAR_COBRANZA' OR recibo_json='{}'";};
            ejecutarSql("ALTER TABLE dbo."+fallo+" WITH NOCHECK ADD CONSTRAINT ck_manual_failure CHECK("+check+")");
            try {
                var response=customer("POST","/api/cobranzas",cuerpo,"seller.test","manual-retry-"+fallo,true);assertEquals(500,response.statusCode());assertEquals("",response.body());
                for(int n=0;n<tablas.size();n++)assertEquals(counts.get(n),scalar("SELECT COUNT(*) FROM dbo."+tablas.get(n)));
                assertEquals(antes,List.of(getJsonGuia("/api/guias/"+a),getJsonGuia("/api/guias/"+b)));
            } finally {ejecutarSql("ALTER TABLE dbo."+fallo+" DROP CONSTRAINT ck_manual_failure");}
        }
        assertEquals(201,customer("POST","/api/cobranzas",cuerpo,"seller.test","manual-retry-operacion",true).statusCode());
    }
    @Test @Order(36) void manualConcurrencia() throws Exception {
        for(int modo=0;modo<3;modo++) {
            int cliente=crearClienteBusqueda("Manual carrera "+modo,null,"manual-race-client-"+modo);
            int a=guiaCobro(cliente,String.format("%06d",850020+modo*2)),b=guiaCobro(cliente,String.format("%06d",850021+modo*2));
            var one=customerRequest("POST","/api/cobranzas",manual(cliente,"150","["+destino(b,"60")+","+destino(a,"90")+"]"),"seller.test","manual-race-a-"+modo,true);
            var two=modo==0?customerRequest("POST","/api/cobranzas",manual(cliente,"150","["+destino(a,"90")+","+destino(b,"60")+"]"),"admin.test","manual-race-b",true)
                :modo==1?customerRequest("POST","/api/cobranzas",fifo(cliente,"150"),"admin.test","manual-race-fifo",true)
                :customerRequest("PATCH","/api/guias/"+a+"/importe",importeRequest(0,"20"),"admin.test","manual-race-correction",true);
            var race=competing(one,two,modo==2?"SELECT id FROM dbo.venta WITH (UPDLOCK,HOLDLOCK) WHERE id="+a:"SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK) WHERE id="+cliente);
            if(modo==0)assertEquals(List.of(201,409),race.stream().map(HttpResponse::statusCode).sorted().toList());
            else if(modo==1) {
                assertEquals(201,race.get(1).statusCode());
                assertTrue(List.of(201,409).contains(race.get(0).statusCode()));
                boolean manualConfirmado=race.get(0).statusCode()==201;
                assertEquals(manualConfirmado?100:0,json.readTree(get("/api/clientes/"+cliente+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
                assertEquals(manualConfirmado?0:50,getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt()+getJsonGuia("/api/guias/"+b).get("saldoPendiente").asInt());
            }
            else if(race.get(0).statusCode()==201)assertEquals(409,race.get(1).statusCode());else {assertEquals(409,race.get(0).statusCode());assertEquals(200,race.get(1).statusCode());}
            assertTrue(getJsonGuia("/api/guias/"+a).get("saldoPendiente").asInt()>=0);assertTrue(getJsonGuia("/api/guias/"+b).get("saldoPendiente").asInt()>=0);
        }
    }    @Test @Order(37) void historialCobranzasContratoYLotes() throws Exception {
        int cliente=crearClienteBusqueda("Historial",null,"hist-client");String ruta="/api/clientes/"+cliente+"/cobranzas";
        assertEquals(0,json.readTree(get(ruta,"seller.test",password).body()).get("content").size());
        assertEquals(404,get("/api/clientes/2147483647/cobranzas","seller.test",password).statusCode());
        assertEquals(404,get("/api/cobranzas/2147483647","seller.test",password).statusCode());
        for(String q:List.of("?page=-1","?size=0","?size=101","?page=x"))assertEquals(400,get(ruta+q,"seller.test",password).statusCode());
        assertEquals(401,get(ruta,null,null).statusCode());assertEquals(401,get(ruta,"inactive.test",password).statusCode());
        int a=guiaCobro(cliente,"860001"),b=guiaCobro(cliente,"860002");
        var directo=customer("POST","/api/cobranzas",cobro(cliente,a,"10"),"seller.test","hist-directo",true);assertEquals(201,directo.statusCode());
        var automatico=customer("POST","/api/cobranzas",fifo(cliente,"120"),"seller.test","hist-fifo",true);assertEquals(201,automatico.statusCode());
        var manual=customer("POST","/api/cobranzas",manual(cliente,"10","["+destino(b,"10")+"]"),"admin.test","hist-manual",true);assertEquals(201,manual.statusCode());
        var recibos=List.of(directo,automatico,manual);var ids=new ArrayList<Integer>();
        for(var recibo:recibos)ids.add(json.readTree(recibo.body()).get("cobranzaId").asInt());
        // Fechas tecnicas iguales: desempate por ID; pago efectivo permanece original.
        for(var recibo:recibos)ejecutarSql("UPDATE dbo.operacion SET registrado_en='2026-11-14T12:00:00' WHERE id="+json.readTree(recibo.body()).get("operacionId").asInt());
        ejecutarSql("UPDATE dbo.cliente SET activo=0,nombre=N'Nombre actual' WHERE id="+cliente);
        var pagina=json.readTree(get(ruta+"?size=2","seller.test",password).body());assertTrue(pagina.get("hasNext").asBoolean());
        assertEquals(ids.get(2).intValue(),pagina.get("content").get(0).get("cobranzaId").asInt());assertEquals(ids.get(1).intValue(),pagina.get("content").get(1).get("cobranzaId").asInt());
        var segunda=json.readTree(get(ruta+"?size=2&page=1","admin.test",password).body());assertFalse(segunda.get("hasNext").asBoolean());assertEquals(ids.get(0).intValue(),segunda.get("content").get(0).get("cobranzaId").asInt());
        for(int n=0;n<3;n++) {
            String path="/api/cobranzas/"+ids.get(n);var response=get(path,"seller.test",password);assertEquals(200,response.statusCode());
            assertEquals(401,get(path,null,null).statusCode());assertEquals(401,get(path,"inactive.test",password).statusCode());
            var c=json.readTree(response.body());assertEquals("Nombre actual",c.get("cliente").get("nombre").asText());assertEquals("2026-11-14T12:00:00Z",c.get("registradoEn").asText());
            var original=json.readTree(recibos.get(n).body());assertEquals(original.get("operacionId"),c.get("operacionId"));assertEquals(original.get("pagoId"),c.get("pago").get("pagoId"));
            assertEquals("2026-01-02",c.get("pago").get("fechaPago").asText());
            assertEquals(users().findByUsername(n==2?"admin.test":"seller.test").orElseThrow().getId().intValue(),c.get("responsable").get("id").asInt());
            var apps=c.get("pago").get("aplicaciones");assertEquals(n==1?2:1,apps.size());int sum=0;var unicos=new HashSet<Integer>();
            for(var app:apps){sum+=app.get("importeAplicado").asInt();assertTrue(unicos.add(app.get("aplicacionId").asInt()));assertEquals(c.get("operacionId"),app.get("operacionId"));assertTrue(app.get("numeroGuia").asText().startsWith("86000"));}
            assertEquals(c.get("pago").get("monto").asInt(),sum);
            for(String sensible:List.of("password","huella","clave_idempotencia","recibo_json","saldoPendiente"))assertFalse(response.body().contains(sensible));
        }
        // Orden principal por instante, incluso con ID anterior.
        ejecutarSql("UPDATE dbo.operacion SET registrado_en='2026-11-15T12:00:00' WHERE id="+json.readTree(directo.body()).get("operacionId").asInt());
        assertEquals(ids.getFirst().intValue(),json.readTree(get(ruta+"?size=1","seller.test",password).body()).get("content").get(0).get("cobranzaId").asInt());
        var stats=context.getBean(EntityManagerFactory.class).unwrap(org.hibernate.SessionFactory.class).getStatistics();stats.setStatisticsEnabled(true);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {
            var service=context.getBean(com.lionsun.cobranzas.service.CobranzaConsultaService.class);
            for(int size:List.of(1,3)){stats.clear();assertEquals(size,service.listar(cliente,0,size).content().size());assertEquals(8,stats.getQueryExecutionCount());}
            stats.clear();service.obtener(ids.get(1));assertEquals(9,stats.getQueryExecutionCount());
        } finally {stats.setStatisticsEnabled(false);org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        for(var recibo:recibos)try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT recibo_json FROM dbo.operacion WHERE id="+json.readTree(recibo.body()).get("operacionId").asInt())){assertTrue(rs.next());assertEquals(recibo.body(),rs.getString(1));}
    }
    @Test @Order(38) void historialEsperaPagoSinLeerParciales() throws Exception {
        int cliente=crearClienteBusqueda("Historial locks",null,"hist-lock-client");int guia=guiaCobro(cliente,"860010");
        var pago=customer("POST","/api/cobranzas",cobro(cliente,guia,"20"),"seller.test","hist-lock-pay",true);assertEquals(201,pago.statusCode());int id=json.readTree(pago.body()).get("cobranzaId").asInt();
        for(String ruta:List.of("/api/clientes/"+cliente+"/cobranzas","/api/cobranzas/"+id)) {
            String confirmado=get(ruta,"seller.test",password).body();
            try(var conn=connection();var st=conn.createStatement()) {
                conn.setAutoCommit(false);st.execute("SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK,ROWLOCK) WHERE id="+cliente);
                st.execute("UPDATE dbo.pago SET monto=99 WHERE cobranza_id="+id);
                int spid;try(var rs=st.executeQuery("SELECT @@SPID")){rs.next();spid=rs.getInt(1);}
                var lectura=client.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).header("Cookie",cookieSesion("seller.test",password)).GET().build(),HttpResponse.BodyHandlers.ofString());
                try{esperarBloqueo(spid,lectura);assertFalse(lectura.isDone());}finally{conn.rollback();}
                var response=lectura.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,response.statusCode());assertEquals(confirmado,response.body());
            }
        }
        // Lector retiene puerta S: un pago real espera y confirma despues del historial completo.
        var tx=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));tx.setReadOnly(true);
        var jdbc=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        var request=customerRequest("POST","/api/cobranzas",cobro(cliente,guia,"10"),"seller.test","hist-lock-next",true);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        java.util.concurrent.CompletableFuture<HttpResponse<String>> writer;
        try {writer=tx.execute(status->{
            context.getBean(com.lionsun.clientes.repository.ClienteRepository.class).bloquearCuentaLectura(cliente).orElseThrow();int spid=jdbc.queryForObject("SELECT @@SPID",Integer.class);
            var future=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());try{esperarBloqueo(spid,future);}catch(Exception e){throw new RuntimeException(e);}
            assertEquals(1,context.getBean(com.lionsun.cobranzas.service.CobranzaConsultaService.class).listar(cliente,0,20).content().size());assertFalse(future.isDone());return future;
        });}finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        assertEquals(201,writer.get(20,java.util.concurrent.TimeUnit.SECONDS).statusCode());assertEquals(2,json.readTree(get("/api/clientes/"+cliente+"/cobranzas","seller.test",password).body()).get("content").size());
    }
    // Fixtures exclusivamente en la base aleatoria autorizada del contenedor.
    private int operacionCreditoFixture(String tipo) throws Exception {
        try (var c=connection();var s=c.prepareStatement("INSERT dbo.operacion(actor_id,tipo,clave_idempotencia,huella_comando,motivo,registrado_en,recibo_json) OUTPUT inserted.id VALUES(?,?,?,?,?,SYSUTCDATETIME(),N'{}')")) {
            s.setInt(1,users().findByUsername("admin.test").orElseThrow().getId());s.setString(2,tipo);
            s.setString(3,UUID.randomUUID().toString());s.setBytes(4,new byte[32]);s.setString(5,"Fixture efimero C1");
            try(var r=s.executeQuery()){assertTrue(r.next());return r.getInt(1);}
        }
    }
    private int pagoCreditoFixture(int cliente,String monto) throws Exception {
        int op=operacionCreditoFixture("REGISTRAR_COBRANZA");
        int cobranza=scalar("INSERT dbo.cobranza(cliente_id,vendedor_id,operacion_id) OUTPUT inserted.id VALUES("+cliente+","+users().findByUsername("admin.test").orElseThrow().getId()+","+op+")");
        return scalar("INSERT dbo.pago(cobranza_id,posicion,codigo_unico,monto,metodo,fecha_pago) OUTPUT inserted.id VALUES("+cobranza+",1,'FIX-C1-"+op+"',"+monto+",'EFECTIVO','2026-01-02')");
    }
    private int aplicacionCreditoFixture(int pago,int guia,String monto) throws Exception {
        int op=scalar("SELECT co.operacion_id FROM dbo.pago p JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE p.id="+pago);
        return scalar("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) OUTPUT inserted.id VALUES("+pago+","+guia+","+op+",1,"+monto+",'2026-01-02')");
    }
    private void compensacionCreditoFixture(int aplicacion,int operacion,String monto) throws Exception {
        ejecutarSql("INSERT dbo.compensacion_aplicacion(aplicacion_id,operacion_id,monto,fecha_efectiva) VALUES("+aplicacion+","+operacion+","+monto+",'2026-01-03')");
    }
    @Test @Order(57) void creditoContratoFuentesYMovimientos() throws Exception {
        int c=crearClienteBusqueda("Credito C1",null,"credito-c1");String ruta="/api/clientes/"+c+"/credito";
        for(String path:List.of(ruta,ruta+"/movimientos")) {
            assertEquals(401,get(path,null,null).statusCode());assertEquals(401,get(path,"inactive.test",password).statusCode());
            var vacio=get(path,"seller.test",password);assertEquals(200,vacio.statusCode(),vacio.body());assertEquals(0,json.readTree(vacio.body()).get("content").size());
            for(String p:List.of("?page=-1","?size=0","?size=101","?page=x"))assertEquals(400,get(path+p,"admin.test",password).statusCode());
            assertEquals(404,get(path.replace("/"+c+"/","/2147483647/"),"seller.test",password).statusCode());
        }
        assertEquals(0,json.readTree(get(ruta,"seller.test",password).body()).get("creditoDisponibleTotal").decimalValue().signum());
        int g1=guiaCobro(c,"893901"),g2=guiaCobro(c,"893902");
        int lleno=pagoCreditoFixture(c,"100.00");aplicacionCreditoFixture(lleno,g1,"100.00");
        int revertido=pagoCreditoFixture(c,"60.00"),ar=aplicacionCreditoFixture(revertido,g1,"60.00");
        int rev=operacionCreditoFixture("REVERTIR_PAGO");compensacionCreditoFixture(ar,rev,"60.00");
        ejecutarSql("INSERT dbo.reversion_pago(pago_id,operacion_id,fecha_efectiva) VALUES("+revertido+","+rev+",'2026-01-03')");
        int parcial=pagoCreditoFixture(c,"120.25"),ap=aplicacionCreditoFixture(parcial,g2,"40.10");
        compensacionCreditoFixture(ap,operacionCreditoFixture("CORREGIR_IMPORTE_GUIA"),"10.00");
        compensacionCreditoFixture(ap,operacionCreditoFixture("CORREGIR_IMPORTE_GUIA"),"5.00");
        int libre=pagoCreditoFixture(c,"50.05");
        int otro=crearClienteBusqueda("Otro credito C1",null,"credito-c1-otro");pagoCreditoFixture(otro,"999.00");
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+c);
        int ops=scalar("SELECT COUNT(*) FROM dbo.operacion"),audits=scalar("SELECT COUNT(*) FROM dbo.historial_cambio");
        String cuerpoCredito=get(ruta+"?size=1","seller.test",password).body();
        assertTrue(cuerpoCredito.contains("\"creditoDisponibleTotal\":145.20"),cuerpoCredito);
        var primera=json.readTree(cuerpoCredito);
        assertEquals(0,new java.math.BigDecimal("145.20").compareTo(primera.get("creditoDisponibleTotal").decimalValue()));
        assertEquals(parcial,primera.get("content").get(0).get("pagoId").asInt());assertTrue(primera.get("hasNext").asBoolean());
        assertEquals(0,new java.math.BigDecimal("25.10").compareTo(primera.get("content").get(0).get("aplicadoNeto").decimalValue()));
        var segunda=json.readTree(get(ruta+"?size=1&page=1","admin.test",password).body());
        assertEquals(libre,segunda.get("content").get(0).get("pagoId").asInt());assertFalse(segunda.get("hasNext").asBoolean());
        var fuera=json.readTree(get(ruta+"?page=2147483647&size=100","seller.test",password).body());
        assertEquals(0,fuera.get("content").size());assertEquals(primera.get("creditoDisponibleTotal"),fuera.get("creditoDisponibleTotal"));
        var cuenta=get("/api/clientes/"+c+"/estado-cuenta","seller.test",password);assertEquals(200,cuenta.statusCode(),cuenta.body());
        assertEquals(0,new java.math.BigDecimal("145.20").compareTo(json.readTree(cuenta.body()).get("creditoDisponible").decimalValue()));
        assertEquals(0,new java.math.BigDecimal("74.90").compareTo(json.readTree(cuenta.body()).get("deudaPendienteTotal").decimalValue()));
        var vistos=new HashSet<String>();var tipos=new HashSet<String>();int cantidad=0;
        for(int page=0;page<6;page++) {
            var response=get(ruta+"/movimientos?size=2&page="+page,"seller.test",password);assertEquals(200,response.statusCode(),response.body());
            var pagina=json.readTree(response.body());
            for(var m:pagina.get("content")) {
                assertTrue(vistos.add(m.get("tipo").asText()+":"+m.get("referenciaId").asInt()));tipos.add(m.get("tipo").asText());cantidad++;
                assertTrue(Set.of(lleno,revertido,parcial,libre).contains(m.get("pagoId").asInt()));
                assertTrue(m.get("importe").decimalValue().signum()>0);assertTrue(m.get("registradoEn").asText().endsWith("Z"));
                assertTrue(m.get("operacionId").asInt()>0);assertTrue(m.get("actorId").asInt()>0);assertFalse(m.get("tipoOperacion").asText().isBlank());
            }
            assertEquals(page<5,pagina.get("hasNext").asBoolean());
        }
        assertEquals(11,cantidad);assertEquals(Set.of("INGRESO_PAGO","APLICACION_PAGO","COMPENSACION_APLICACION","REVERSION_PAGO"),tipos);
        var vacia=get(ruta+"/movimientos?page=2147483647&size=100","admin.test",password);assertEquals(200,vacia.statusCode(),vacia.body());assertEquals(0,json.readTree(vacia.body()).get("content").size());
        assertEquals(ops,scalar("SELECT COUNT(*) FROM dbo.operacion"));assertEquals(audits,scalar("SELECT COUNT(*) FROM dbo.historial_cambio"));
        for(String secreto:List.of("password","huella","recibo_json"))assertFalse(primera.toString().contains(secreto));
        var stats=context.getBean(EntityManagerFactory.class).unwrap(org.hibernate.SessionFactory.class).getStatistics();stats.setStatisticsEnabled(true);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        try {
            var servicio=context.getBean(com.lionsun.cobranzas.service.CreditoConsultaService.class);
            for(int size:List.of(1,100)) {
                stats.clear();servicio.obtener(c,0,size);assertEquals(2,stats.getQueryExecutionCount());
                stats.clear();servicio.movimientos(c,0,size);assertEquals(3,stats.getQueryExecutionCount());
            }
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("sin.rol","unused",List.of()));
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->servicio.obtener(c,0,20));
        } finally {stats.setStatisticsEnabled(false);org.springframework.security.core.context.SecurityContextHolder.clearContext();}
    }
    @Test @Order(58) void creditoIntegridadFueraDePagina() throws Exception {
        int c=crearClienteBusqueda("Credito integridad",null,"credito-integridad"),g=guiaCobro(c,"892010");
        int p=pagoCreditoFixture(c,"10.00"),a=aplicacionCreditoFixture(p,g,"11.00");
        String ruta="/api/clientes/"+c+"/credito";
        for(int escenario=0;escenario<3;escenario++) {
            for(String path:List.of(ruta+"?page=999",ruta+"/movimientos?page=999","/api/clientes/"+c+"/estado-cuenta")) {
                var r=get(path,"seller.test",password);assertEquals(500,r.statusCode(),r.body());
                assertFalse(r.body().contains("SELECT"));assertFalse(r.body().contains("dbo."));
            }
            if(escenario==0) {
                ejecutarSql("UPDATE dbo.aplicacion_pago SET monto_aplicado=10 WHERE id="+a);
                compensacionCreditoFixture(a,operacionCreditoFixture("CORREGIR_IMPORTE_GUIA"),"11.00");
            } else if(escenario==1) {
                ejecutarSql("UPDATE dbo.compensacion_aplicacion SET monto=5 WHERE aplicacion_id="+a);
                int op=operacionCreditoFixture("REVERTIR_PAGO");
                ejecutarSql("INSERT dbo.reversion_pago(pago_id,operacion_id,fecha_efectiva) VALUES("+p+","+op+",'2026-01-03')");
            }
        }
        ejecutarSql("UPDATE dbo.compensacion_aplicacion SET monto=10 WHERE aplicacion_id="+a);
        assertEquals(200,get(ruta,"seller.test",password).statusCode());
        assertEquals(0,json.readTree(get(ruta,"seller.test",password).body()).get("creditoDisponibleTotal").decimalValue().signum());
    }
    @Test @Order(59) void creditoLecturasEsperanEscritor() throws Exception {
        int c=crearClienteBusqueda("Credito locks",null,"credito-locks");int p=pagoCreditoFixture(c,"10.00");
        for(String ruta:List.of("/api/clientes/"+c+"/credito","/api/clientes/"+c+"/credito/movimientos","/api/clientes/"+c+"/estado-cuenta")) {
            var antes=get(ruta,"seller.test",password);assertEquals(200,antes.statusCode(),antes.body());
            try(var conn=connection();var st=conn.createStatement()) {
                conn.setAutoCommit(false);st.execute("SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK,ROWLOCK) WHERE id="+c);
                st.execute("UPDATE dbo.pago SET monto=99 WHERE id="+p);int spid;
                try(var rs=st.executeQuery("SELECT @@SPID")){rs.next();spid=rs.getInt(1);}
                var lectura=client.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).header("Cookie",cookieSesion("seller.test",password)).GET().build(),HttpResponse.BodyHandlers.ofString());
                try {esperarBloqueo(spid,lectura);assertFalse(lectura.isDone());}finally {conn.rollback();}
                try {
                    var despues=lectura.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,despues.statusCode(),despues.body());assertEquals(antes.body(),despues.body());
                } catch(java.util.concurrent.TimeoutException fallo) {
                    var evidencia=new StringBuilder(java.time.Instant.now()+" ruta="+ruta+" fase=GET-despues-rollback cliente="+c+" escritor="+spid+" futureDone="+lectura.isDone()+"\n");
                    for(var hilo:java.lang.management.ManagementFactory.getThreadMXBean().dumpAllThreads(true,true))evidencia.append(hilo).append('\n');
                    try(var diagnostico=connection();var consulta=diagnostico.createStatement()) {
                        consulta.setQueryTimeout(3);
                        try(var filas=consulta.executeQuery("SELECT session_id,blocking_session_id,wait_type,wait_time,command FROM sys.dm_exec_requests WHERE database_id=DB_ID()")) {
                            while(filas.next())evidencia.append("SQL ").append(filas.getInt(1)).append(" bloqueador=").append(filas.getInt(2)).append(" espera=").append(filas.getString(3)).append(" ms=").append(filas.getInt(4)).append(" comando=").append(filas.getString(5)).append('\n');
                        }
                    } catch(Exception diagnostico) {evidencia.append("Diagnostico no disponible: ").append(diagnostico.getClass().getSimpleName());}
                    Files.writeString(Path.of("target/credito-c1-diagnostico.txt"),evidencia,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
                    throw fallo;
                }
            }
        }
    }
    @Test @Order(60) void reversionCreditoModalidadesEHistorial() throws Exception {
        for(int caso=0;caso<4;caso++) {
            int c=crearClienteBusqueda("C2 modalidad "+caso,null,"c2-modal-"+caso);
            int g1=guiaCobro(c,"89300"+caso),g2=guiaCobro(c,"89301"+caso);
            int p=pagoCreditoFixture(c,"100.00");
            int cob=scalar("SELECT cobranza_id FROM dbo.pago WHERE id="+p);
            String reciboAntes;try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT recibo_json FROM dbo.operacion WHERE id=(SELECT operacion_id FROM dbo.cobranza WHERE id="+cob+")")){rs.next();reciboAntes=rs.getString(1);}
            int neto=0,posterior=0;
            if(caso>0) {
                int a=aplicacionCreditoFixture(p,g1,"40.00");neto=40;
                if(caso>=2) {
                    compensacionCreditoFixture(a,operacionCreditoFixture("CORREGIR_IMPORTE_GUIA"),"10.00");neto=30;
                    posterior=operacionCreditoFixture("CORREGIR_IMPORTE_GUIA");
                    ejecutarSql("UPDATE dbo.operacion SET actor_id="+users().findByUsername("seller.test").orElseThrow().getId()+" WHERE id="+posterior);
                    int monto=caso==2?20:70;
                    scalar("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) OUTPUT inserted.id VALUES("+p+","+g2+","+posterior+",1,"+monto+",'2026-01-04')");neto+=monto;
                    // Original ya neutralizado: no debe recibir otra compensación de cero.
                    int op=operacionCreditoFixture("CORREGIR_IMPORTE_GUIA");
                    int anulada=scalar("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) OUTPUT inserted.id VALUES("+p+","+g1+","+op+",1,10,'2026-01-04')");
                    compensacionCreditoFixture(anulada,op,"10.00");
                }
            }
            int otro=pagoCreditoFixture(c,"5.00"); // No debe modificarse por la reversión de p.
            String ruta="/api/cobranzas/"+cob;
            var h=get(ruta,"seller.test",password);assertEquals(200,h.statusCode(),h.body());
            var apps=json.readTree(h.body()).get("pago").get("aplicaciones");
            if(caso==0)assertEquals(0,apps.size());
            else {
                assertEquals("INICIAL",apps.get(0).get("origen").asText());
                if(caso>=2) {
                    assertEquals("POSTERIOR",apps.get(1).get("origen").asText());
                    assertEquals(posterior,apps.get(1).get("operacionId").asInt());
                    assertEquals(users().findByUsername("seller.test").orElseThrow().getId().intValue(),apps.get(1).get("actorId").asInt());
                    assertEquals(1,apps.get(0).get("compensaciones").size());
                    assertEquals(30,apps.get(0).get("importeNeto").asInt());
                    assertEquals(0,apps.get(2).get("importeNeto").asInt());
                }
            }
            var lista=get("/api/clientes/"+c+"/cobranzas","admin.test",password);assertEquals(200,lista.statusCode(),lista.body());
            assertEquals(2,json.readTree(lista.body()).get("content").size());
            assertEquals(105-neto,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
            String key="c2-rev-"+caso;
            assertEquals(403,customer("POST",rutaReversion(p),MOTIVO_REV,"seller.test",key,true).statusCode());
            var rev=customer("POST",rutaReversion(p),MOTIVO_REV,"admin.test",key,true);assertEquals(201,rev.statusCode(),rev.body());
            assertEquals(caso==0?0:caso==1?1:2,json.readTree(rev.body()).get("aplicaciones").size());
            assertEquals(rev.body(),customer("POST",rutaReversion(p),MOTIVO_REV,"admin.test",key,true).body());
            assertEquals(409,customer("POST",rutaReversion(p),MOTIVO_REV,"admin.test",key+"-otra",true).statusCode());
            assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.aplicacion_pago a WHERE a.pago_id="+p+" AND a.monto_aplicado<>(SELECT COALESCE(SUM(c.monto),0) FROM dbo.compensacion_aplicacion c WHERE c.aplicacion_id=a.id)"));
            assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.reversion_pago WHERE pago_id="+otro));
            var cuenta=json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body());assertEquals(200,cuenta.get("deudaPendienteTotal").asInt());assertEquals(5,cuenta.get("creditoDisponible").asInt());
            h=get(ruta,"seller.test",password);assertEquals(200,h.statusCode(),h.body());assertEquals("REVERTIDO",json.readTree(h.body()).get("pago").get("estado").asText());
            assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE pago_id="+p));
            try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT recibo_json FROM dbo.operacion WHERE id=(SELECT operacion_id FROM dbo.cobranza WHERE id="+cob+")")){rs.next();assertEquals(reciboAntes,rs.getString(1));}
        }
    }
    @Test @Order(61) void reversionCreditoCarreraEInconsistencia() throws Exception {
        Files.writeString(Path.of("target/c2-carrera-eventos.txt"),"RUN "+java.time.Instant.now()+"\n");
        var monitor=java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        var anterior=new java.util.concurrent.atomic.AtomicReference<String>("");
        monitor.scheduleAtFixedRate(()->{
            try {
                var pool=context.getBean(HikariDataSource.class);var mx=pool.getHikariPoolMXBean();
                String foto="Hikari active="+mx.getActiveConnections()+" idle="+mx.getIdleConnections()+" waiting="+mx.getThreadsAwaitingConnection()+" total="+mx.getTotalConnections();
                if(!foto.equals(anterior.getAndSet(foto)))eventoCarreraCredito(foto);
            } catch(Exception e){System.err.println("Observador C2: "+e.getClass().getSimpleName());}
        },0,250,java.util.concurrent.TimeUnit.MILLISECONDS);
        try {
        capturarContenedorCredito("inicio");
        try(var c=connection();var s=c.createStatement()) {
            assertTrue(c.getAutoCommit());assertEquals(database,c.getCatalog());
            s.setQueryTimeout(3);
            s.execute("CREATE EVENT SESSION lionsun_c2_deadlock ON SERVER ADD EVENT sqlserver.xml_deadlock_report ADD TARGET package0.ring_buffer WITH (MAX_DISPATCH_LATENCY=1 SECONDS)");
            s.execute("ALTER EVENT SESSION lionsun_c2_deadlock ON SERVER STATE=START");
            eventoCarreraCredito("XE temporal iniciado en contenedor propio");
        }
        eventoCarreraCredito("preparacion usuarios; contexto activo="+context.isActive());
        if(users().findByUsername("admin.test").isEmpty())bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt();
        eventoCarreraCredito("usuarios preparados");
        int c=crearClienteBusqueda("C2 carreras",null,"c2-carrera"),g=guiaCobro(c,"893020");
        int p=pagoCreditoFixture(c,"50.00"),op=operacionCreditoFixture("CORREGIR_IMPORTE_GUIA");
        int a=scalar("INSERT dbo.aplicacion_pago(pago_id,venta_id,operacion_id,secuencia,monto_aplicado,fecha_aplicacion) OUTPUT inserted.id VALUES("+p+","+g+","+op+",1,60,'2026-01-04')");
        int ops=scalar("SELECT COUNT(*) FROM dbo.operacion");
        var invalido=customer("POST",rutaReversion(p),MOTIVO_REV,"admin.test","c2-invalida",true);assertEquals(500,invalido.statusCode(),invalido.body());
        assertEquals(ops,scalar("SELECT COUNT(*) FROM dbo.operacion"));assertEquals(0,scalar("SELECT COUNT(*) FROM dbo.reversion_pago WHERE pago_id="+p));
        ejecutarSql("UPDATE dbo.aplicacion_pago SET monto_aplicado=30 WHERE id="+a);
        var uno=customerRequest("POST",rutaReversion(p),MOTIVO_REV,"admin.test","c2-race-a",true);
        var dos=customerRequest("POST",rutaReversion(p),MOTIVO_REV,"admin.test","c2-race-b",true);
        var resultados=competirReversionCreditoDiagnosticada(uno,dos,c);
        assertEquals(List.of(201,409),resultados.stream().map(HttpResponse::statusCode).sorted().toList());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.compensacion_aplicacion WHERE aplicacion_id="+a));
        assertEquals(30,scalar("SELECT SUM(monto) FROM dbo.compensacion_aplicacion WHERE aplicacion_id="+a));
        assertEquals(0,scalar("SELECT SUM(a.monto_aplicado-COALESCE(c.monto,0)) FROM dbo.aplicacion_pago a LEFT JOIN (SELECT aplicacion_id,SUM(monto) monto FROM dbo.compensacion_aplicacion GROUP BY aplicacion_id) c ON c.aplicacion_id=a.id WHERE a.pago_id="+p));
        assertEquals(0,json.readTree(get("/api/clientes/"+c+"/credito","seller.test",password).body()).get("creditoDisponibleTotal").asInt());
        assertEquals(100,json.readTree(get("/api/guias/"+g,"seller.test",password).body()).get("saldoPendiente").asInt());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.operacion WHERE clave_idempotencia IN ('c2-race-a','c2-race-b')"));
        int ganadora=resultados.get(0).statusCode()==201?0:1;
        assertEquals(resultados.get(ganadora).body(),customer("POST",rutaReversion(p),MOTIVO_REV,"admin.test",ganadora==0?"c2-race-a":"c2-race-b",true).body());
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.reversion_pago WHERE pago_id="+p));
        assertEquals(1,scalar("SELECT COUNT(*) FROM dbo.historial_cambio WHERE pago_id="+p));
        var mx=context.getBean(HikariDataSource.class).getHikariPoolMXBean();
        assertEquals(0,mx.getActiveConnections());assertEquals(0,mx.getThreadsAwaitingConnection());
        eventoCarreraCredito("financiero OK; una reversion, una compensacion, una operacion/auditoria; replay identico; credito=0 saldo=100; pool devuelto");
        } catch(Throwable fallo) {
            excepcionCarreraCredito("fallo prueba",fallo);throw fallo;
        } finally {
            monitor.shutdownNow();
            try{capturarGrafoCredito();}catch(Exception e){excepcionCarreraCredito("captura grafo finally",e);}
            try{capturarContenedorCredito("fin");}catch(Exception e){System.err.println("Captura C2: "+e.getClass().getSimpleName());}
        }
    }
    private void capturarGrafoCredito() throws Exception {
        // Independiente de transacciones del fixture/negocio. Nunca requiere que las assertions aprueben.
        try(var c=connection();var s=c.createStatement()) {
            assertTrue(c.getAutoCommit());assertEquals(database,c.getCatalog());s.setQueryTimeout(3);
            for(String sesion:List.of("lionsun_c2_deadlock","system_health")) {
                try(var r=s.executeQuery("SELECT CAST(t.target_data AS nvarchar(max)) FROM sys.dm_xe_session_targets t JOIN sys.dm_xe_sessions x ON x.address=t.event_session_address WHERE x.name='"+sesion+"' AND t.target_name='ring_buffer'")) {
                    if(r.next()) {
                        String xml=r.getString(1);Files.writeString(Path.of("target/c2-grafo-"+sesion+".xml"),xml);
                        assertFalse(xml.contains("name=\"xml_deadlock_report\""),"Deadlock capturado: "+sesion);
                        eventoCarreraCredito("XE "+sesion+" capturado sin deadlocks");
                    }
                }
            }
            var mapa=new StringBuilder();
            try(var r=s.executeQuery("SELECT DB_ID(),p.hobt_id,OBJECT_SCHEMA_NAME(p.object_id),OBJECT_NAME(p.object_id),i.name FROM sys.partitions p JOIN sys.indexes i ON i.object_id=p.object_id AND i.index_id=p.index_id")) {
                while(r.next())mapa.append(r.getInt(1)).append(' ').append(r.getLong(2)).append(' ').append(r.getString(3)).append('.').append(r.getString(4)).append(' ').append(r.getString(5)).append('\n');
            }
            Files.writeString(Path.of("target/c2-grafo-recursos.txt"),mapa);
            s.execute("ALTER EVENT SESSION lionsun_c2_deadlock ON SERVER STATE=STOP");
            s.execute("DROP EVENT SESSION lionsun_c2_deadlock ON SERVER");
            eventoCarreraCredito("grafos XE y mapa de recursos capturados en finally");
        }
    }
    private void excepcionCarreraCredito(String etapa,Throwable fallo) throws Exception {
        for(Throwable causa=fallo;causa!=null;causa=causa.getCause()) {
            eventoCarreraCredito(etapa+" excepcion="+causa.getClass().getName()+
                (causa instanceof SQLException sqlError?" SQLState="+sqlError.getSQLState()+" codigo="+sqlError.getErrorCode():""));
        }
    }
    private void capturarContenedorCredito(String etapa) throws Exception {
        var info=sql.getDockerClient().inspectContainerCmd(sql.getContainerId()).exec();
        eventoCarreraCredito("contenedor "+etapa+" id="+sql.getContainerId()+" running="+info.getState().getRunning()+" oom="+info.getState().getOOMKilled()+" reinicios="+info.getRestartCount()+" contexto="+context.isActive()+" poolClosed="+context.getBean(HikariDataSource.class).isClosed());
        Files.writeString(Path.of("target/c2-conexiones-contenedor-"+etapa+".log"),sql.getLogs());
        if(Boolean.TRUE.equals(info.getState().getRunning())) {
            var motor=sql.execInContainer("sh","-c","tail -n 160 /var/opt/mssql/log/errorlog");
            Files.writeString(Path.of("target/c2-conexiones-sql-"+etapa+".log"),motor.getStdout());
            var recursos=sql.execInContainer("sh","-c","for f in /sys/fs/cgroup/memory.events /sys/fs/cgroup/memory.current /sys/fs/cgroup/cpu.stat; do if [ -f $f ]; then echo $f; cat $f; fi; done");
            Files.writeString(Path.of("target/c2-conexiones-recursos-"+etapa+".txt"),recursos.getStdout());
        }
    }
    private synchronized void eventoCarreraCredito(String evento) throws Exception {
        Files.writeString(Path.of("target/c2-carrera-eventos.txt"),java.time.Instant.now()+" nano="+System.nanoTime()+" hilo="+Thread.currentThread().getName()+" "+evento+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
    }
    private List<HttpResponse<String>> competirReversionCreditoDiagnosticada(HttpRequest uno,HttpRequest dos,int cliente) throws Exception {
        assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
        var clave=new ThreadLocal<String>();
        var sesiones=new java.util.concurrent.ConcurrentHashMap<String,Integer>();
        var llegaron=new java.util.concurrent.CountDownLatch(2);
        var enPuerta=java.util.concurrent.ConcurrentHashMap.<String>newKeySet();
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(context.getBean(javax.sql.DataSource.class));
        var proxies=List.of((org.springframework.aop.framework.Advised)context.getBean(com.lionsun.operaciones.repository.OperacionRepository.class),
            (org.springframework.aop.framework.Advised)context.getBean(com.lionsun.clientes.repository.ClienteRepository.class),
            (org.springframework.aop.framework.Advised)context.getBean(com.lionsun.guias.repository.VentaRepository.class));
        org.aopalliance.intercept.MethodInterceptor traza=inv->{
            String metodo=inv.getMethod().getName();
            if(metodo.equals("saveAndFlush") && inv.getArguments()[0] instanceof com.lionsun.operaciones.entity.Operacion op && op.getClave().startsWith("c2-race-")) {
                clave.set(op.getClave());
                assertTrue(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
                sesiones.put(op.getClave(),jdbc.queryForObject("SELECT @@SPID",Integer.class));
                String llave=op.getClave();int sesion=sesiones.get(llave);
                org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization(){
                    @Override public void afterCompletion(int estado) {
                        try {eventoCarreraCredito(llave+" spid="+sesion+" transaccion="+(estado==STATUS_COMMITTED?"COMMIT":estado==STATUS_ROLLED_BACK?"ROLLBACK":"UNKNOWN"));}
                        catch(Exception e){System.err.println("Observacion transaccion C2: "+e.getClass().getSimpleName());}
                    }
                });
            }
            boolean registrar=clave.get()!=null && List.of("saveAndFlush","bloquearCuentaCobro","lockById").contains(metodo);
            if(registrar)eventoCarreraCredito(clave.get()+" spid="+sesiones.get(clave.get())+" antes="+metodo);
            if(metodo.equals("bloquearCuentaCobro") && clave.get()!=null && enPuerta.add(clave.get())) {
                assertTrue(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
                llegaron.countDown();
            }
            try {
                var resultado=inv.proceed();
                if(registrar)eventoCarreraCredito(clave.get()+" despues="+metodo+
                    (resultado instanceof com.lionsun.operaciones.entity.Operacion op?" operacionId="+op.getId():""));
                return resultado;
            } catch(Throwable fallo) {
                if(registrar)excepcionCarreraCredito(clave.get()+" error="+metodo,fallo);
                throw fallo;
            }
        };
        var advisor=new org.springframework.aop.support.DefaultPointcutAdvisor(traza);
        proxies.forEach(p->p.addAdvisor(0,advisor));
        try(var httpUno=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
            var httpDos=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
            var conn=connection();var st=conn.createStatement()) {
            eventoCarreraCredito("A preparacion autenticacion/CSRF");
            uno=ownCsrf(httpUno,uno);eventoCarreraCredito("A CSRF 200 preparado");
            eventoCarreraCredito("B preparacion autenticacion/CSRF");
            dos=ownCsrf(httpDos,dos);eventoCarreraCredito("B CSRF 200 preparado");
            int puerta;try(var rs=st.executeQuery("SELECT @@SPID")){rs.next();puerta=rs.getInt(1);}
            conn.setAutoCommit(false);st.execute("SELECT id FROM dbo.cliente WITH (XLOCK,HOLDLOCK) WHERE id="+cliente);
            eventoCarreraCredito("fixture puerta="+puerta+" retenida; cliente="+cliente);
            var primero=httpUno.sendAsync(uno,HttpResponse.BodyHandlers.ofString());
            var segundo=httpDos.sendAsync(dos,HttpResponse.BodyHandlers.ofString());
            primero.whenComplete((r,e)->{try{eventoCarreraCredito("A HTTP="+(r==null?"sin respuesta":r.statusCode()));if(e!=null)excepcionCarreraCredito("A HTTP",e);}catch(Exception x){System.err.println("Traza HTTP A C2");}});
            segundo.whenComplete((r,e)->{try{eventoCarreraCredito("B HTTP="+(r==null?"sin respuesta":r.statusCode()));if(e!=null)excepcionCarreraCredito("B HTTP",e);}catch(Exception x){System.err.println("Traza HTTP B C2");}});
            boolean ambos=false;
            try {
                ambos=llegaron.await(20,java.util.concurrent.TimeUnit.SECONDS);
                assertTrue(ambos,"Ambas transacciones deben llegar al punto de puerta");
                assertEquals(2,new HashSet<>(sesiones.values()).size());
                assertFalse(primero.isDone());assertFalse(segundo.isDone());
                eventoCarreraCredito("solapamiento demostrado: dos transacciones activas en puerta, sesiones="+sesiones+" fixture retiene X");
            } finally {conn.rollback();eventoCarreraCredito("fixture rollback completo; sesiones="+sesiones);}
            var resultados=List.of(primero.get(30,java.util.concurrent.TimeUnit.SECONDS),segundo.get(30,java.util.concurrent.TimeUnit.SECONDS));
            eventoCarreraCredito("HTTP="+resultados.stream().map(HttpResponse::statusCode).toList()+" ambos="+ambos);
            return resultados;
        } finally {proxies.forEach(p->p.removeAdvisor(advisor));clave.remove();}
    }
    @Test @Order(39) void estadoCuentaTotalesYUltimoPago() throws Exception {
        int c=crearClienteBusqueda("Cuenta",null,"cuenta-cliente");String ruta="/api/clientes/"+c+"/estado-cuenta";
        var vacio=json.readTree(get(ruta,"seller.test",password).body());
        assertEquals(0,vacio.get("deudaPendienteTotal").decimalValue().signum());assertTrue(vacio.get("ultimoPago").isNull());
        assertEquals(404,get("/api/clientes/2147483647/estado-cuenta","seller.test",password).statusCode());
        assertEquals(401,get(ruta,null,null).statusCode());assertEquals(401,get(ruta,"inactive.test",password).statusCode());
        int a=guiaCobro(c,"870001"),b=guiaCobro(c,"870002");
        assertEquals(200,customer("PATCH","/api/guias/"+a+"/importe",importeRequest(0,"130"),"seller.test","cuenta-cargo",true).statusCode());
        assertEquals(200,customer("PATCH","/api/guias/"+a+"/importe",importeRequest(1,"90"),"seller.test","cuenta-abono",true).statusCode());
        for(int n=3;n<=22;n++)guiaCobro(c,String.format("870%03d",n));
        var sinPago=json.readTree(get(ruta,"seller.test",password).body());assertTrue(sinPago.get("ultimoPago").isNull());assertEquals(2190,sinPago.get("importeVigenteTotal").asInt());
        var directo=customer("POST","/api/cobranzas",cobro(c,a,"10"),"seller.test","cuenta-directo",true);assertEquals(201,directo.statusCode());
        var fifo=customer("POST","/api/cobranzas",fifo(c,"100"),"seller.test","cuenta-fifo",true);assertEquals(201,fifo.statusCode());
        var manual=customer("POST","/api/cobranzas",manual(c,"20","["+destino(b,"20")+"]"),"admin.test","cuenta-manual",true);assertEquals(201,manual.statusCode());
        // Misma fecha efectiva: gana ID; fecha técnica se mantiene independiente.
        var actual=json.readTree(get(ruta,"admin.test",password).body());
        assertEquals(2060,actual.get("deudaPendienteTotal").asInt());assertEquals(130,actual.get("totalAplicado").asInt());assertEquals(21,actual.get("cantidadGuiasPendientes").asInt());
        assertEquals(json.readTree(manual.body()).get("pagoId"),actual.get("ultimoPago").get("pagoId"));
        int pagoManual=json.readTree(manual.body()).get("pagoId").asInt();
        ejecutarSql("UPDATE dbo.pago SET fecha_pago='2025-12-31' WHERE id="+pagoManual);
        ejecutarSql("UPDATE dbo.cliente SET activo=0 WHERE id="+c);
        actual=json.readTree(get(ruta,"seller.test",password).body());
        assertEquals(json.readTree(fifo.body()).get("pagoId"),actual.get("ultimoPago").get("pagoId"));assertEquals("2026-01-02",actual.get("ultimoPago").get("fechaPago").asText());
        assertTrue(actual.get("ultimoPago").get("registradoEn").asText().endsWith("Z"));assertEquals(100,actual.get("ultimoPago").get("monto").asInt());
        for(String campo:List.of("password","huella","recibo_json"))assertFalse(actual.toString().contains(campo));
        var stats=context.getBean(EntityManagerFactory.class).unwrap(org.hibernate.SessionFactory.class).getStatistics();stats.setStatisticsEnabled(true);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
        // V10 añade la lectura por lote de cierres/anulaciones; sigue sin N+1.
        try{stats.clear();context.getBean(com.lionsun.clientes.service.EstadoCuentaService.class).obtener(c);assertEquals(8,stats.getQueryExecutionCount());}
        finally{stats.setStatisticsEnabled(false);org.springframework.security.core.context.SecurityContextHolder.clearContext();}
        for(var recibo:List.of(directo,fifo,manual))try(var conn=connection();var st=conn.createStatement();var rs=st.executeQuery("SELECT recibo_json FROM dbo.operacion WHERE id="+json.readTree(recibo.body()).get("operacionId").asInt())){assertTrue(rs.next());assertEquals(recibo.body(),rs.getString(1));}
        int liquidado=crearClienteBusqueda("Liquidado",null,"cuenta-liquidado");int g=guiaCobro(liquidado,"870030");
        assertEquals(201,customer("POST","/api/cobranzas",cobro(liquidado,g,"100"),"seller.test","cuenta-liquidar",true).statusCode());
        var cero=json.readTree(get("/api/clientes/"+liquidado+"/estado-cuenta","seller.test",password).body());assertEquals(0,cero.get("cantidadGuiasPendientes").asInt());assertEquals(0,cero.get("deudaPendienteTotal").asInt());assertEquals(100,cero.get("totalAplicado").asInt());
    }
    @Test @Order(41) void estadoCuentaRetieneLecturaContraComandosReales() throws Exception {
        int c=crearClienteBusqueda("Cuenta comandos",null,"cuenta-comandos");int g=guiaCobro(c,"870041");
        var tx=new org.springframework.transaction.support.TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));tx.setReadOnly(true);
        var jdbc=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        var service=context.getBean(com.lionsun.clientes.service.EstadoCuentaService.class);
        for(boolean pago:List.of(false,true)){
            var request=pago?customerRequest("POST","/api/cobranzas",cobro(c,g,"10"),"seller.test","cuenta-real-pay",true)
                :customerRequest("PATCH","/api/guias/"+g+"/importe",importeRequest(0,"130"),"seller.test","cuenta-real-corr",true);
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("seller.test","unused",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_VENDEDOR")));
            java.util.concurrent.CompletableFuture<HttpResponse<String>> writer;
            try{writer=tx.execute(status->{
                var antes=service.obtener(c);assertEquals(pago?130:100,antes.deudaPendienteTotal().intValueExact());
                int spid=jdbc.queryForObject("SELECT @@SPID",Integer.class);
                var futuro=client.sendAsync(request,HttpResponse.BodyHandlers.ofString());
                try{esperarBloqueo(spid,futuro);}catch(Exception e){throw new RuntimeException(e);}
                assertFalse(futuro.isDone());assertEquals(antes,service.obtener(c));return futuro;
            });}finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}
            assertEquals(pago?201:200,writer.get(20,java.util.concurrent.TimeUnit.SECONDS).statusCode());
        }
        assertEquals(120,json.readTree(get("/api/clientes/"+c+"/estado-cuenta","seller.test",password).body()).get("deudaPendienteTotal").asInt());
    }
    @Test @Order(40) void estadoCuentaBloqueosPagoYCorreccion() throws Exception {
        int c=crearClienteBusqueda("Cuenta locks",null,"cuenta-locks");int g=guiaCobro(c,"870040");String ruta="/api/clientes/"+c+"/estado-cuenta";
        String antes=get(ruta,"seller.test",password).body();
        for(boolean pago:List.of(true,false))try(var conn=connection();var st=conn.createStatement()){
            conn.setAutoCommit(false);
            st.execute("SELECT id FROM dbo.cliente WITH ("+(pago?"XLOCK":"HOLDLOCK")+",ROWLOCK) WHERE id="+c);
            if(!pago)st.execute("SELECT id FROM dbo.venta WITH (XLOCK,HOLDLOCK,ROWLOCK) WHERE id="+g);
            int spid;try(var rs=st.executeQuery("SELECT @@SPID")){rs.next();spid=rs.getInt(1);}
            var lectura=client.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+ruta)).header("Cookie",cookieSesion("seller.test",password)).GET().build(),HttpResponse.BodyHandlers.ofString());
            try{esperarBloqueo(spid,lectura);assertFalse(lectura.isDone());}finally{conn.rollback();}
            var response=lectura.get(20,java.util.concurrent.TimeUnit.SECONDS);assertEquals(200,response.statusCode());assertEquals(antes,response.body());
        }
    }
}
