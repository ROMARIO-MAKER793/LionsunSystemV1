package com.lionsun.integration;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.entity.Usuario;
import com.lionsun.enums.RolUsuario;
import com.lionsun.f1.FirstAdministrator;
import com.lionsun.repository.UsuarioRepository;
import com.lionsun.testsupport.ContainerOnlyDriver;
import com.lionsun.testsupport.IsolatedSqlServer;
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
    private final String database = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String password = "Ls!" + UUID.randomUUID() + "x9";
    private int port;
    private final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    private final JsonMapper json = JsonMapper.builder().build();
    private UsuarioRepository users() { return context.getBean(UsuarioRepository.class); }

    @BeforeAll void start() throws Exception {
        sql = IsolatedSqlServer.newContainer();
        sql.start();
        try (var connection = DriverManager.getConnection(sql.getJdbcUrl(), sql.getUsername(), sql.getPassword());
                var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE [" + database + "]");
        }
        capability = ContainerOnlyDriver.authorize(sql, database);
        try (var connection = connection(); var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT COUNT(*) FROM sys.tables")) {
            assertTrue(result.next()); assertEquals(0, result.getInt(1), "Database must start empty");
        }
        boot();
    }
    private void boot() {
        context = new SpringApplicationBuilder(LionsunSystemV1Application.class)
                .initializers(application -> {
                    if (!sql.isRunning()) throw new IllegalStateException("Test container is not running");
                    if (!(application instanceof GenericApplicationContext generic))
                        throw new IllegalStateException("Cannot install the isolated test datasource");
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
                    properties.put("server.port", "0");
                    properties.put("server.address", "127.0.0.1");
                    properties.put("spring.main.banner-mode", "off");
                    application.getEnvironment().getPropertySources().addFirst(
                            new MapPropertySource("owned-container-only", properties));
                }).run();
        port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
    }
    private Connection connection() throws SQLException {
        var properties = new Properties();
        properties.setProperty("user", sql.getUsername()); properties.setProperty("password", sql.getPassword());
        return new ContainerOnlyDriver().connect(capability, properties);
    }
    private HttpResponse<String> get(String path, String username, String secret) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET();
        if (username != null) builder.header("Authorization", basic(username, secret));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
    private String basic(String username, String secret) {
        return "Basic " + Base64.getEncoder().encodeToString((username + ":" + secret).getBytes(StandardCharsets.UTF_8));
    }
    private HttpResponse<String> post(String body, String username, boolean csrf) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/admin/usuarios"))
                .header("Authorization", basic(username, password)).header("Content-Type", "application/json");
        if (csrf) {
            var token = json.readTree(get("/api/auth/csrf", username, password).body());
            builder.header(token.get("headerName").asText(), token.get("token").asText());
        }
        return client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    @Test @Order(1) void flywayMigratesEmptyDatabaseAndHibernateValidatesOnlyUsuario() throws Exception {
        assertEquals("validate", context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals(Set.of(Usuario.class), context.getBean(EntityManagerFactory.class).getMetamodel()
                .getEntities().stream().map(entity -> entity.getJavaType()).collect(java.util.stream.Collectors.toSet()));
        try (var connection = connection(); var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT version, success FROM dbo.flyway_schema_history WHERE version IS NOT NULL")) {
            assertTrue(result.next()); assertEquals("1", result.getString(1)); assertTrue(result.getBoolean(2)); assertFalse(result.next());
        }
        assertTrue(users().findAll().isEmpty());
    }
    @Test @Order(2) void bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt() {
        context.getBean(FirstAdministrator.class).create("Administrador de prueba", "Admin.Test", password);
        assertThrows(IllegalStateException.class, () -> context.getBean(FirstAdministrator.class)
                .create("Otro", "otro.admin", password));
        var administrator = users().findByUsername("admin.test").orElseThrow();
        assertEquals(RolUsuario.ADMINISTRADOR, administrator.getRol());
        assertNotEquals(password, administrator.getPasswordHash());
        assertTrue(administrator.getPasswordHash().startsWith("$2"));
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
        var mappings = context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);
        assertTrue(mappings.getHandlerMethods().values().stream().allMatch(handler ->
                handler.getBeanType().getName().startsWith("com.lionsun.f1.")
                || handler.getBeanType().getName().startsWith("org.springframework.boot.")));
        assertFalse(context.containsBean("ventaServiceImpl")); assertFalse(context.containsBean("pagoRepository"));
        for (String path : List.of("/api/ventas", "/api/pagos", "/api/clientes", "/ventas", "/pagos", "/api/usuarios"))
            assertEquals(403, get(path, "admin.test", password).statusCode());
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
    @Test @Order(8) void secondBootPreservesUsersAndDoesNotRecreateTables() throws Exception {
        long count = users().count(); int id = users().findByUsername("admin.test").orElseThrow().getId();
        context.close(); context = null; boot();
        assertEquals(count, users().count()); assertEquals(id, users().findByUsername("admin.test").orElseThrow().getId());
        assertEquals(200, get("/api/auth/me", "admin.test", password).statusCode());
        try (var connection = connection(); var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE version='1' AND success=1")) {
            assertTrue(result.next()); assertEquals(1, result.getInt(1));
        }
        Files.writeString(Path.of("target/f1-auth-report.txt"), "database=owned disposable SQL Server\n"
                + "flyway=V1; hibernate=validate; secondBoot=OK\nconnectionsViaGuard="
                + ContainerOnlyDriver.CONNECTIONS.get() + "\nlegacyEndpoints=INACTIVE\n");
    }
    @AfterAll void stop() {
        try { if (context != null) context.close(); }
        finally {
            if (capability != null) ContainerOnlyDriver.revoke(capability);
            if (sql != null) sql.close();
        }
    }
}
