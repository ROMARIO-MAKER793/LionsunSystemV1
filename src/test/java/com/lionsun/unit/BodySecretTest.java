package com.lionsun.unit;

import com.lionsun.configuracion.ConfiguracionBodySecret;
import com.lionsun.operaciones.exception.BodySecretNoDisponible;
import com.lionsun.operaciones.repository.*;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.*;
import com.lionsun.operaciones.service.impl.BodySecretServiceImpl;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BodySecretTest {
    static final String MIEMBROS = "101:20000000001,202:20000000002,303:20000000003,404:20000000004";
    private final BodySecretRepository repo = mock(BodySecretRepository.class);
    private final ReporteDeudoresRepository deudores = mock(ReporteDeudoresRepository.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TransactionStatus estado = mock(TransactionStatus.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-30T04:59:59Z"), ZoneOffset.UTC);
    private final LocalDate fecha = LocalDate.of(2026,11,29);
    private List<BodySecretRepository.Identidad> identidades;
    private BodySecretServiceImpl servicio(String habilitado, String miembros) {
        return new BodySecretServiceImpl(new ConfiguracionBodySecret(habilitado, miembros), repo, deudores, tx, clock);
    }
    @BeforeEach void preparar() {
        when(tx.getTransaction(any())).thenReturn(estado);
        identidades = List.of(new BodySecretRepository.Identidad(101,"Empresa ficticia A","20000000001"),
                new BodySecretRepository.Identidad(202,"Empresa ficticia B","20000000002"),
                new BodySecretRepository.Identidad(303,"Empresa ficticia C","20000000003"),
                new BodySecretRepository.Identidad(404,"Empresa ficticia D","20000000004"));
        when(repo.identidades(anyList())).thenReturn(identidades);
        var deudas = List.of("0.00","0.10","0.20","100.15");
        for(int i=0;i<4;i++) cuenta(identidades.get(i).id(), deudas.get(i), (i+1)+"0.00");
    }
    private void cuenta(int id, String deuda, String credito) {
        var monto = new BigDecimal(deuda);
        when(deudores.totales(id,fecha)).thenReturn(new ReporteDeudoresRepository.Resultado(0,new Totales(1,monto,0,BigDecimal.ZERO,List.of())));
        when(deudores.cliente(id,fecha)).thenReturn(Optional.of(new ClienteDeudor(id,"Empresa ficticia",false,monto,0,new BigDecimal(credito),null,null,List.of(),null)));
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.clear(); }
    @Test void cuatroIncluidoCeroSumaExactaCreditosSeparadosUnaLecturaSinEscrituras() {
        var r = servicio("true",MIEMBROS).consultar();
        assertEquals("BODY_SECRET",r.codigo()); assertEquals("Body Secret",r.nombre()); assertEquals("PEN",r.moneda());
        assertEquals(clock.instant(),r.consultadoEn()); assertEquals(new BigDecimal("100.45"),r.deudaTotal());
        assertEquals(4,r.empresas().size()); assertEquals(new BigDecimal("0.00"),r.empresas().getFirst().deudaPendiente());
        assertEquals(new BigDecimal("10.00"),r.empresas().getFirst().creditoDisponible());
        assertEquals(new BigDecimal("40.00"),r.empresas().getLast().creditoDisponible());
        assertEquals("Empresa ficticia A",r.empresas().getFirst().razonSocial());
        verify(tx).getTransaction(argThat(d -> d.isReadOnly() && d.getIsolationLevel()==4096)); verify(tx).commit(estado);
        verify(repo).identidades(List.of(101,202,303,404));
        for(var e:r.empresas()) { verify(deudores).totales(e.clienteId(),fecha); verify(deudores).cliente(e.clienteId(),fecha); }
        verifyNoMoreInteractions(repo,deudores,tx); // Solo métodos de consulta y commit de lectura.
    }
    @Test void centavosGrandesNoPasanPorDouble() {
        cuenta(404,"99999999999999999.99","0.00");
        assertEquals(new BigDecimal("100000000000000000.29"),servicio("true",MIEMBROS).consultar().deudaTotal());
    }
    @Test void deshabilitadoNoConsultaSql() {
        assertEquals("BODY_SECRET_NO_HABILITADO",assertThrows(BodySecretNoDisponible.class,()->servicio("false",MIEMBROS).consultar()).codigo());
        verifyNoInteractions(repo,deudores,tx);
    }
    @ParameterizedTest @ValueSource(strings={"", "101:20000000001", "101:20000000001,101:20000000002,303:20000000003,404:20000000004",
            "101:20000000001,202:20000000001,303:20000000003,404:20000000004", "101:xxx,202:20000000002,303:20000000003,404:20000000004",
            "2147483648:20000000001,202:20000000002,303:20000000003,404:20000000004", "0:20000000001,202:20000000002,303:20000000003,404:20000000004",
            "101:20000000001,202:20000000002,303:20000000003,404:20000000004,"})
    void configuracionInvalidaSinSql(String miembros) {
        assertEquals("BODY_SECRET_CONFIGURACION_INVALIDA",assertThrows(BodySecretNoDisponible.class,()->servicio("true",miembros).consultar()).codigo());
        verifyNoInteractions(repo,deudores,tx);
    }
    @Test void habilitacionInvalidaNoActivaLaFuncion() {
        assertThrows(BodySecretNoDisponible.class,()->servicio("si",MIEMBROS).consultar()); verifyNoInteractions(tx);
    }
    @Test void clienteInexistenteNoEntregaParcial() {
        when(repo.identidades(anyList())).thenReturn(identidades.subList(0,3));
        assertThrows(BodySecretNoDisponible.class,()->servicio("true",MIEMBROS).consultar()); verify(tx).rollback(estado); verifyNoInteractions(deudores);
    }
    @Test void rucDiscordanteNoExponeValoresNiCalculaSaldos() {
        var filas = new ArrayList<>(identidades); filas.set(3,new BodySecretRepository.Identidad(404,"Empresa","20000000009"));
        when(repo.identidades(anyList())).thenReturn(filas);
        var e = assertThrows(BodySecretNoDisponible.class,()->servicio("true",MIEMBROS).consultar());
        assertFalse(e.getMessage().contains("20000000009")); assertFalse(e.getMessage().contains("20000000004"));
        verify(tx).rollback(estado); verifyNoInteractions(deudores);
    }
    @Test void cuentaConIntegridadInvalidaRevierteLectura() {
        when(deudores.totales(404,fecha)).thenReturn(new ReporteDeudoresRepository.Resultado(1,null));
        assertEquals(500,assertThrows(ResponseStatusException.class,()->servicio("true",MIEMBROS).consultar()).getStatusCode().value());
        verify(tx).rollback(estado); verify(tx,never()).commit(any());
    }
    @Test void sinSnapshotNoHayFallback() {
        when(tx.getTransaction(any())).thenThrow(new CannotCreateTransactionException("interno"));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->servicio("true",MIEMBROS).consultar()).getStatusCode().value());
        verifyNoInteractions(repo,deudores);
    }
    @Test void noAdmiteTransaccionExterior() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        assertThrows(IllegalStateException.class,()->servicio("true",MIEMBROS).consultar()); verifyNoInteractions(tx);
    }
    @Test void contratoHttpExitosoIncluyeIdentidadYDecimales() throws Exception {
        var controller = new com.lionsun.operaciones.controller.BodySecretController(servicio("true",MIEMBROS));
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
        var respuesta = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/admin/reportes/body-secret"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn();
        var json = tools.jackson.databind.json.JsonMapper.builder().build().readTree(respuesta.getResponse().getContentAsString());
        assertEquals("BODY_SECRET",json.get("codigo").asString());
        assertEquals(4,json.get("empresas").size());
        assertEquals("20000000001",json.get("empresas").get(0).get("documento").asString());
        assertEquals(new BigDecimal("100.45"),json.get("deudaTotal").decimalValue());
    }
    @Test void springSinPropiedadesDejaFuncionDeshabilitada() {
        try(var contexto = new org.springframework.context.annotation.AnnotationConfigApplicationContext(ConfiguracionBodySecret.class)) {
            assertEquals("BODY_SECRET_NO_HABILITADO",assertThrows(BodySecretNoDisponible.class,
                    ()->contexto.getBean(ConfiguracionBodySecret.class).miembrosValidados()).codigo());
        }
    }
    @Test void springResuelveConfiguracionExternaSinDatosVersionadosDeProduccion() {
        try(var contexto = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
            contexto.getEnvironment().getPropertySources().addFirst(new org.springframework.core.env.MapPropertySource("fixture",
                    Map.of("lionsun.body-secret.habilitado","true","lionsun.body-secret.miembros",MIEMBROS)));
            contexto.register(ConfiguracionBodySecret.class); contexto.refresh();
            assertEquals(List.of(101,202,303,404),contexto.getBean(ConfiguracionBodySecret.class).miembrosValidados().stream()
                    .map(ConfiguracionBodySecret.Miembro::clienteId).toList());
        }
    }
}
