package com.lionsun.unit;

import com.lionsun.operaciones.dto.ReporteVentasResponse.*;
import com.lionsun.operaciones.repository.ReporteVentasRepository;
import com.lionsun.operaciones.repository.ReporteVentasRepository.*;
import com.lionsun.operaciones.service.impl.ReporteVentasServiceImpl;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReporteVentasTest {
    private final ReporteVentasRepository repo = mock(ReporteVentasRepository.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TransactionStatus status = mock(TransactionStatus.class);
    private final LocalDate fecha = LocalDate.of(2099, 1, 1);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-21T00:00:00Z"), ZoneOffset.UTC);
    private final ReporteVentasServiceImpl service = new ReporteVentasServiceImpl(repo, tx, clock);
    private Importes importes(String i, String c, String a, String n) {
        return new Importes(new BigDecimal(i), new BigDecimal(c), new BigDecimal(a), new BigDecimal(n));
    }
    @BeforeEach void preparar() {
        when(tx.getTransaction(any())).thenReturn(status);
        when(repo.totales(any(), any(), any(), any())).thenReturn(new Totales(0,
                new Metricas(importes("100", "10", "20", "90"), importes("0", "10", "20", "90"), 1, 1)));
        when(repo.guias(any(), any(), any(), any(), any(), anyLong(), anyInt())).thenReturn(List.of());
        when(repo.grupos(any(), any(), any(), any(), any(), anyLong(), anyInt())).thenReturn(List.of());
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.clear(); }
    private void estado(int codigo, org.junit.jupiter.api.function.Executable accion) {
        assertEquals(codigo, assertThrows(ResponseStatusException.class, accion).getStatusCode().value());
    }
    @Test void formulasFechasFuturasYPaginaIndependiente() {
        when(repo.contarGuias(any(), any(), any(), any(), any())).thenReturn(5L);
        var r = service.obtener(fecha, fecha, 2, 3, Perspectiva.ENTREGA, 1, 2);
        assertEquals(new BigDecimal("0.00"), r.ventasPorEntrega().importeVigenteActual());
        assertEquals(new BigDecimal("-10.00"), r.ventasPorEntrega().correccionesNetasAcumuladas());
        assertEquals(new BigDecimal("-100.00"), r.movimientosVentasPeriodo().neto());
        assertEquals(5, r.guias().totalElementos()); assertEquals(3, r.guias().totalPaginas());
        assertTrue(r.guias().hasNext()); assertEquals(clock.instant(), r.consultadoEn());
        verify(repo).guias(fecha, fecha, 2, 3, Perspectiva.ENTREGA, 2L, 2);
        verify(tx).getTransaction(argThat(d -> d.getIsolationLevel() == 4096 && d.isReadOnly()));
        verify(tx).commit(status);
    }
    @Test void parametrosInvalidosNoAbrenTransaccion() {
        estado(400, () -> service.obtener(null, fecha, null, null, Perspectiva.ENTREGA, 0, 20));
        estado(400, () -> service.obtener(fecha, fecha.minusDays(1), null, null, Perspectiva.ENTREGA, 0, 20));
        estado(400, () -> service.obtener(fecha, fecha, 0, null, Perspectiva.ENTREGA, 0, 20));
        estado(400, () -> service.obtener(fecha, fecha, null, -1, Perspectiva.ENTREGA, 0, 20));
        estado(400, () -> service.obtener(fecha, fecha, null, null, null, 0, 20));
        estado(400, () -> service.obtener(fecha, fecha, null, null, Perspectiva.ENTREGA, -1, 20));
        estado(400, () -> service.obtener(fecha, fecha, null, null, Perspectiva.ENTREGA, 0, 0));
        estado(400, () -> service.obtener(fecha, fecha, null, null, Perspectiva.ENTREGA, 0, 101));
        estado(400, () -> service.agrupar(fecha, fecha, null, null, null, 0, 20));
        verifyNoInteractions(tx);
    }
    @Test void integridadImpideConsultarPagina() {
        when(repo.totales(any(), any(), any(), any())).thenReturn(new Totales(1, null));
        estado(500, () -> service.obtener(fecha, fecha, null, null, Perspectiva.ENTREGA, 0, 20));
        verify(tx).rollback(status);
        verify(repo, never()).guias(any(), any(), any(), any(), any(), anyLong(), anyInt());
    }
    @Test void precisionInvalidaNoSeRedondea() {
        when(repo.totales(any(), any(), any(), any())).thenReturn(new Totales(0,
                new Metricas(importes("1.001", "0", "0", "0"), importes("0", "0", "0", "0"), 1, 0)));
        estado(500, () -> service.agrupar(fecha, fecha, null, null, Agrupacion.CLIENTE, 0, 20));
        verify(tx).rollback(status);
    }
    @Test void transaccionExteriorSeRechaza() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        assertThrows(IllegalStateException.class,
                () -> service.obtener(fecha, fecha, null, null, Perspectiva.ENTREGA, 0, 20));
        verifyNoInteractions(tx);
    }
    @Test void snapshotNoDisponibleSinFallback() {
        when(repo.totales(any(), any(), any(), any())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException(
                "interno", new java.sql.SQLException("privado", "", 3952)));
        estado(503, () -> service.obtener(fecha, fecha, null, null, Perspectiva.ENTREGA, 0, 20));
        verify(tx).rollback(status); verify(tx, times(1)).getTransaction(any());
    }
}
