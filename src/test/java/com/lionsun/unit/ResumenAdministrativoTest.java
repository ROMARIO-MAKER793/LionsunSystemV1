package com.lionsun.unit;

import com.lionsun.operaciones.repository.ResumenAdministrativoRepository;
import com.lionsun.operaciones.repository.ResumenAdministrativoRepository.Resumen;
import com.lionsun.operaciones.service.impl.ResumenAdministrativoServiceImpl;
import com.lionsun.testsupport.ConciliacionFinanciera;
import com.lionsun.testsupport.ConciliacionFinanciera.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResumenAdministrativoTest {
    private final ResumenAdministrativoRepository repo = mock(ResumenAdministrativoRepository.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TransactionStatus status = mock(TransactionStatus.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-19T04:59:59.123456Z"), ZoneOffset.UTC);
    private final ResumenAdministrativoServiceImpl service = new ResumenAdministrativoServiceImpl(repo, tx, clock);
    private final LocalDate fecha = LocalDate.of(2026, 1, 1);
    private final Map<String,Object> datos = new HashMap<>();

    @BeforeEach void preparar() {
        when(tx.getTransaction(any())).thenReturn(status);
        Resumen fila = mock(Resumen.class, inv -> {
            if(datos.containsKey(inv.getMethod().getName()))return datos.get(inv.getMethod().getName());
            if(inv.getMethod().getReturnType()==BigDecimal.class)return dinero("0");
            if(inv.getMethod().getReturnType()==Long.class)return Long.valueOf(0);
            return Integer.valueOf(0);
        });
        when(repo.consultar(any(), any())).thenReturn(fila);
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.clear(); }
    private static BigDecimal dinero(String n) { return ConciliacionFinanciera.dinero(n); }
    private void monto(String nombre, String n) { datos.put("get"+nombre, dinero(n)); }
    private void balance(Resultado r) {
        datos.put("getDeuda",r.deuda());datos.put("getCredito",r.credito());
        datos.put("getObligacion",r.obligaciones());datos.put("getAplicadoGuias",r.aplicado());
        datos.put("getAplicadoPagos",r.aplicado());datos.put("getDineroVigente",r.originales().subtract(r.revertidos()));
    }

    @ParameterizedTest(name="pago {0}, aplicado {1}: deuda {2}, credito {3}")
    @CsvSource({"0,0,100,0", "40,40,60,0", "100,100,0,0", "140,100,0,40", "140,125,25,15"})
    void nuevaParcialCompletaSobrepagoYC4(String pago,String aplicado,String deuda,String credito) {
        boolean c4=aplicado.equals("125");
        var ajustes=new ArrayList<Ajuste>();ajustes.add(new Ajuste(1,1,"INICIAL",dinero("100")));
        if(c4)ajustes.add(new Ajuste(2,2,"INICIAL",dinero("50")));
        var pagos=pago.equals("0")?List.<Pago>of():List.of(new Pago(1,dinero(pago),false));
        var apps=new ArrayList<Aplicacion>();
        if(!aplicado.equals("0"))apps.add(new Aplicacion(1,1,1,1,1,dinero(c4?"100":aplicado)));
        if(c4)apps.add(new Aplicacion(2,1,2,2,1,dinero("25")));
        balance(ConciliacionFinanciera.calcular(ajustes,pagos,apps,List.of()));
        monto("InicialEntrega",c4?"150":"100");monto("Bruto",pago);
        var r=service.obtener(fecha,fecha);
        assertEquals(dinero(deuda),r.saldosActuales().deudaTotal());
        assertEquals(dinero(credito),r.saldosActuales().creditoDisponible());
        assertEquals(dinero(pago),r.cobranzasPeriodo().bruto()); // C4 no agrega otro ingreso.
    }

    @ParameterizedTest
    @CsvSource({"CORRECCION_ABONO,20,80,false,0,20", "ANULACION,100,0,true,0,100", "CORRECCION_ABONO,20,80,false,80,0"})
    void correccionAnulacionYReversion(String tipo,String abono,String obligacion,boolean anulada,String deuda,String credito) {
        boolean revertido=deuda.equals("80");
        var ajustes=List.of(new Ajuste(1,1,"INICIAL",dinero("100")),new Ajuste(2,1,tipo,dinero(abono)));
        var comps=new ArrayList<Compensacion>();comps.add(new Compensacion(1,1,dinero(abono)));
        if(revertido)comps.add(new Compensacion(2,1,dinero("80")));
        balance(ConciliacionFinanciera.calcular(ajustes,List.of(new Pago(1,dinero("100"),revertido)),
                List.of(new Aplicacion(1,1,1,1,1,dinero("100"))),comps,anulada?Set.of(1):Set.of()));
        monto("InicialEntrega","100");monto(anulada?"AnulacionesEntrega":"AbonosEntrega",abono);
        var r=service.obtener(fecha,fecha);
        assertEquals(dinero(obligacion),r.ventasPorEntrega().importeVigenteActual());
        assertEquals(dinero(deuda),r.saldosActuales().deudaTotal());assertEquals(dinero(credito),r.saldosActuales().creditoDisponible());
    }

    @Test void flujosIndependientesAdmitenNegativosYBrutoRevertido() {
        monto("Bruto","100");monto("Reversiones","140");
        monto("AbonosPeriodo","20");monto("AnulacionesPeriodo","100");
        var r=service.obtener(fecha,fecha);
        assertEquals(dinero("100"),r.cobranzasPeriodo().bruto());assertEquals(dinero("-40"),r.cobranzasPeriodo().neto());
        assertEquals(dinero("-120"),r.movimientosVentasPeriodo().neto());
        monto("Bruto","0");assertEquals(dinero("-140"),service.obtener(fecha.plusDays(1),fecha.plusDays(1)).cobranzasPeriodo().neto());
    }
    @Test void entregaActualNoImponeFechaDeInicialHistorico() {
        monto("InicialEntrega","100.01"); // Guía movida a otro período: el INICIAL no está en ese período.
        var r=service.obtener(fecha,fecha);
        assertEquals(dinero("100.01"),r.ventasPorEntrega().importeInicial());
        assertEquals(dinero("0"),r.movimientosVentasPeriodo().iniciales());
    }
    @Test void vacioSnapshotYMetadatos() {
        var r=service.obtener(fecha,fecha);
        assertEquals(dinero("0"),r.saldosActuales().deudaTotal());assertEquals(0,r.saldosActuales().guiasNoAnuladas());
        assertEquals(clock.instant(),r.consultadoEn());assertEquals("America/Lima",r.zonaNegocio());
        verify(tx).getTransaction(argThat(d->d.getIsolationLevel()==4096 && d.isReadOnly()));
        verify(tx).commit(status);verify(tx,never()).rollback(any());
    }
    @Test void invalidoYCentavosNoSeOcultan() {
        datos.put("getInvalido",1);assertEquals(500,assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha)).getStatusCode().value());
        datos.put("getInvalido",0);monto("Deuda","1");assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha));
        monto("Deuda","0");datos.put("getBruto",new BigDecimal("0.001"));assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha));
        verify(tx,times(3)).rollback(status);
    }
    @Test void parametrosYTransaccionExterior() {
        assertThrows(ResponseStatusException.class,()->service.obtener(null,fecha));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha.plusDays(1),fecha));
        TransactionSynchronizationManager.setActualTransactionActive(true);
        assertThrows(IllegalStateException.class,()->service.obtener(fecha,fecha));verifyNoInteractions(repo,tx);
    }
    @Test void indisponibilidadSinFallback() {
        when(repo.consultar(any(),any())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("interno",
                new java.sql.SQLException("privado","",3952)));
        var e=assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha));
        assertEquals(503,e.getStatusCode().value());assertFalse(e.getMessage().contains("privado"));
        verify(tx).rollback(status);verify(repo).consultar(fecha,fecha);
    }
}
