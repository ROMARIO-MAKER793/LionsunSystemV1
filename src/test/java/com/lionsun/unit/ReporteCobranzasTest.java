package com.lionsun.unit;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository.Resumen;
import com.lionsun.operaciones.service.impl.ReporteCobranzasServiceImpl;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReporteCobranzasTest {
    private final ReporteCobranzasRepository repo=mock(ReporteCobranzasRepository.class);
    private final PlatformTransactionManager tx=mock(PlatformTransactionManager.class);
    private final TransactionStatus status=mock(TransactionStatus.class);
    private final LocalDate fecha=LocalDate.of(2099,1,1);
    private final ReporteCobranzasServiceImpl service=new ReporteCobranzasServiceImpl(repo,tx,Clock.systemUTC());
    @BeforeEach void preparar() {
        when(tx.getTransaction(any())).thenReturn(status);
        when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(0,new BigDecimal("10.01"),new BigDecimal("20.02"),2,1));
        when(repo.eventos(any(),any(),any(),any(),any(),anyLong(),anyInt())).thenReturn(List.of());
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.clear(); }
    @Test void netoNegativoPaginacionYFuturo() {
        var r=service.obtener(fecha,fecha,null,null,null,1,2);
        assertEquals(new BigDecimal("-10.01"),r.totales().neto());
        assertEquals(3,r.movimientos().totalElementos()); assertEquals(2,r.movimientos().totalPaginas());
        assertFalse(r.movimientos().hasNext());
        verify(tx).getTransaction(argThat(d->d.isReadOnly() && d.getIsolationLevel()==4096)); verify(tx).commit(status);
    }
    @Test void parametros() {
        assertThrows(ResponseStatusException.class,()->service.obtener(null,fecha,null,null,null,0,20));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha.minusDays(1),null,null,null,0,20));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,0,null,null,0,20));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,null,null,-1,0,20));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,null,null,null,-1,20));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,null,null,null,0,101));
        assertThrows(ResponseStatusException.class,()->service.agrupar(fecha,fecha,null,null,null,null,0,20));
        verifyNoInteractions(tx);
    }
    @Test void integridad() {
        when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(1,BigDecimal.ZERO,BigDecimal.ZERO,0,0));
        assertEquals(500,assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,null,null,null,0,20)).getStatusCode().value());
        verify(tx).rollback(status); verify(repo,never()).eventos(any(),any(),any(),any(),any(),anyLong(),anyInt());
    }
    @Test void centavosExactos() {
        when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(0,new BigDecimal("0.001"),BigDecimal.ZERO,1,0));
        assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,null,null,null,0,20)); verify(tx).rollback(status);
    }
    @Test void exteriorRechazado() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        assertThrows(IllegalStateException.class,()->service.obtener(fecha,fecha,null,null,null,0,20)); verifyNoInteractions(tx);
    }
    @Test void snapshotSinFallback() {
        when(repo.totales(any(),any(),any(),any(),any())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("interno",new java.sql.SQLException("privado","",3952)));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->service.obtener(fecha,fecha,null,null,null,0,20)).getStatusCode().value());
        verify(tx).rollback(status); verify(tx,times(1)).getTransaction(any());
    }
}
