package com.lionsun.testsupport;

import com.lionsun.LionsunSystemV1Application;
import com.lionsun.identidad.service.PrimerAdministradorService;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

/** Solo fixtures nuevos de PREPROD: nunca acepta URL, base o volumen externos. */
public final class ServidorPreproduccion implements AutoCloseable {
    public static final LocalDate DIA = LocalDate.of(2026,11,30);
    private final String base = "lionsun_f1_" + UUID.randomUUID().toString().replace("-", "");
    private final String secreto = "Ls!" + UUID.randomUUID() + "x9";
    private final AtomicInteger numeros = new AtomicInteger(100);
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newHttpClient();
    private SesionesPrueba sesiones = new SesionesPrueba();
    private MSSQLServerContainer sql;
    private String capacidad;
    private ConfigurableApplicationContext contexto;
    private int puerto;
    public JdbcTemplate jdbc;

    public ServidorPreproduccion() throws Exception {
        if (!Boolean.getBoolean("lionsun.preprod.aislado"))
            throw new IllegalStateException("Se requiere servidor independiente y -Dlionsun.preprod.aislado=true");
        // No iniciar un segundo motor si el servidor ya contiene SQL activo.
        if (DockerClientFactory.instance().client().listContainersCmd().exec().stream()
                .anyMatch(c -> c.getImage().toLowerCase(Locale.ROOT).contains("mssql")))
            throw new IllegalStateException("Hay SQL Server activo; no se inicia otro motor");
        try {
            sql = IsolatedSqlServer.newContainer(); sql.start();
            try (var cn = DriverManager.getConnection(sql.getJdbcUrl(),sql.getUsername(),sql.getPassword()); var st = cn.createStatement()) {
                st.execute("CREATE DATABASE ["+base+"]");
                st.execute("ALTER DATABASE ["+base+"] SET ALLOW_SNAPSHOT_ISOLATION ON");
            }
            capacidad = ContainerOnlyDriver.authorize(sql,base);
            abrir("false", "");
            contexto.getBean(PrimerAdministradorService.class).crear("Administrador ficticio","admin.pp",secreto);
            var hash = contexto.getBean(PasswordEncoder.class).encode(secreto);
            for (String rol : List.of("VENDEDOR","LECTOR"))
                jdbc.update("INSERT dbo.usuario(nombre,username,password_hash,rol,activo,version,creado_en) VALUES(?,?,?,?,1,0,SYSUTCDATETIME())",
                        "Usuario ficticio",rol.equals("LECTOR")?"lector.pp":"seller.pp",hash,rol);
        } catch (Exception | Error e) { close(); throw e; }
    }
    public void configurarBody(String habilitado,String miembros) {
        contexto.close(); contexto=null; sesiones=new SesionesPrueba(); abrir(habilitado,miembros);
    }
    private void abrir(String habilitado,String miembros) {
        contexto = new SpringApplicationBuilder(LionsunSystemV1Application.class).initializers(app -> {
            if (!sql.isRunning() || !(app instanceof GenericApplicationContext generic)) throw new IllegalStateException();
            generic.registerBean("relojPreproduccion",BeanPostProcessor.class,()->new BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean,String nombre) {
                    return nombre.equals("applicationClock") ? Clock.fixed(Instant.parse("2026-11-30T15:00:00Z"),ZoneOffset.UTC) : bean;
                }
            });
            generic.registerBean("dataSource",HikariDataSource.class,()->{
                var ds=new HikariDataSource(); ds.setDriverClassName(ContainerOnlyDriver.class.getName());
                ds.setJdbcUrl(capacidad); ds.setUsername(sql.getUsername()); ds.setPassword(sql.getPassword()); ds.setMaximumPoolSize(3); return ds;
            },d->d.setDestroyMethodName("close"));
            Map<String,Object> p=new HashMap<>();
            for(String prefijo:List.of("spring.datasource","spring.flyway")) {
                p.put(prefijo+".url",capacidad); p.put(prefijo+".driver-class-name",ContainerOnlyDriver.class.getName());
                p.put(prefijo+(prefijo.endsWith("flyway")?".user":".username"),sql.getUsername()); p.put(prefijo+".password",sql.getPassword());
            }
            p.put("spring.flyway.enabled","true"); p.put("spring.flyway.clean-disabled","true");
            p.put("spring.jpa.hibernate.ddl-auto","validate"); p.put("spring.sql.init.mode","never");
            p.put("LIONSUN_BOOTSTRAP_ADMIN","false"); p.put("server.port","0"); p.put("server.address","127.0.0.1");
            p.put("server.servlet.session.cookie.secure","false"); p.put("spring.main.banner-mode","off");
            p.put("lionsun.body-secret.habilitado",habilitado); p.put("lionsun.body-secret.miembros",miembros);
            app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("preprod-owned-only",p));
        }).run();
        puerto=Integer.parseInt(contexto.getEnvironment().getProperty("local.server.port")); jdbc=new JdbcTemplate(contexto.getBean(javax.sql.DataSource.class));
    }
    public HttpResponse<String> enviar(String metodo,String ruta,Object datos,String usuario,String clave) throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+puerto+ruta));
        if(usuario!=null) b.header("Cookie",sesiones.cookie("http://127.0.0.1:"+puerto,usuario,secreto));
        if(!metodo.equals("GET")) {
            var token=json.readTree(enviar("GET","/api/auth/csrf",null,usuario,null).body());
            b.header(token.get("headerName").asString(),token.get("token").asString());
            b.header("Content-Type","application/json"); if(clave!=null)b.header("Idempotency-Key",clave);
        }
        b.method(metodo,metodo.equals("GET")?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(datos)));
        return http.send(b.build(),HttpResponse.BodyHandlers.ofString());
    }
    public JsonNode get(String ruta) throws Exception { var r=enviar("GET",ruta,null,"admin.pp",null); assertEquals(200,r.statusCode()); return json.readTree(r.body()); }
    public JsonNode post(String ruta,Object datos) throws Exception {
        var r=enviar("POST",ruta,datos,"admin.pp",UUID.randomUUID().toString()); assertEquals(201,r.statusCode()); return json.readTree(r.body());
    }
    public int cliente(String nombre,String documento) throws Exception {
        return post("/api/clientes",Map.of("nombre",nombre,"documento",documento)).get("cliente").get("id").asInt();
    }
    public String numero() { return String.format(Locale.ROOT,"%06d",numeros.incrementAndGet()); }
    public Map<String,Object> datosGuia(int cliente,String numero,LocalDate fecha,String monto) {
        return Map.of("clienteId",cliente,"numeroGuia",numero,"fechaEntrega",fecha.toString(),"cantidadDocenas",1,"importeTotal",new BigDecimal(monto));
    }
    public int guia(int cliente,LocalDate fecha,String monto) throws Exception {
        return post("/api/guias",datosGuia(cliente,numero(),fecha,monto)).get("guia").get("id").asInt();
    }
    public JsonNode pago(int cliente,String monto,String metodo) throws Exception {
        return post("/api/cobranzas",Map.of("clienteId",cliente,"monto",new BigDecimal(monto),"metodoPago",metodo,"fechaPago",DIA.toString(),"modoDistribucion","FIFO"));
    }
    public List<String> snapshot() {
        var filas=new ArrayList<String>();
        for(String tabla:List.of("cliente","venta","ajuste","cobranza","pago","aplicacion_pago","compensacion_aplicacion","reversion_pago","operacion","historial_cambio"))
            filas.add(jdbc.queryForObject("SELECT COALESCE((SELECT * FROM dbo."+tabla+" ORDER BY id FOR JSON PATH),'[]')",String.class));
        return filas;
    }
    public static void monto(String esperado,JsonNode actual) { assertEquals(0,new BigDecimal(esperado).compareTo(actual.decimalValue())); }
    @Override public void close() {
        try { if(contexto!=null)contexto.close(); }
        finally { if(capacidad!=null)ContainerOnlyDriver.revoke(capacidad); if(sql!=null)sql.stop(); }
    }
}
