package com.lionsun.unit;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.*;
import com.lionsun.operaciones.repository.ReporteDeudoresRepository;
import com.lionsun.operaciones.repository.ReporteDeudoresRepository.Resultado;
import com.lionsun.operaciones.service.impl.ReporteDeudoresServiceImpl;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReporteDeudoresTest {
    private final ReporteDeudoresRepository repo=mock(ReporteDeudoresRepository.class);
    private final PlatformTransactionManager tx=mock(PlatformTransactionManager.class);
    private final TransactionStatus status=mock(TransactionStatus.class);
    private final Clock clock=mock(Clock.class);
    private final ReporteDeudoresServiceImpl service=new ReporteDeudoresServiceImpl(repo,tx,clock);
    private final List<ImporteTramo> ceros=Arrays.stream(Tramo.values()).map(t->new ImporteTramo(t,new BigDecimal("0.00"),0)).toList();
    @BeforeEach void preparar() {
        when(tx.getTransaction(any())).thenReturn(status);
        when(clock.instant()).thenReturn(Instant.parse("2026-11-23T04:59:59Z"));
        when(repo.totales(any(),any())).thenReturn(new Resultado(0,new Totales(0,new BigDecimal("0.00"),0,new BigDecimal("0.00"),ceros)));
        when(repo.clientes(any(),any(),any(),anyLong(),anyInt())).thenReturn(List.of());
        when(repo.cliente(any(),any())).thenReturn(Optional.empty());
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.clear(); }
    @Test void fechaUnicaLimaSnapshotYVacio() {
        var r=service.listar(null,Orden.ANTIGUEDAD,0,20);
        assertEquals(LocalDate.of(2026,11,22),r.fechaConsulta()); assertEquals(0,r.clientes().totalElementos());
        verify(clock,times(1)).instant(); verify(tx).getTransaction(argThat(d->d.getIsolationLevel()==4096 && d.isReadOnly())); verify(tx).commit(status);
    }
    @Test void parametrosInvalidos() {
        assertThrows(ResponseStatusException.class,()->service.listar(0,Orden.DEUDA,0,20));
        assertThrows(ResponseStatusException.class,()->service.listar(null,null,0,20));
        assertThrows(ResponseStatusException.class,()->service.listar(null,Orden.DEUDA,-1,20));
        assertThrows(ResponseStatusException.class,()->service.listar(null,Orden.DEUDA,0,101));
        assertThrows(ResponseStatusException.class,()->service.guias(null,0,20)); verifyNoInteractions(tx);
    }
    @Test void integridadAntesDePagina() {
        when(repo.totales(any(),any())).thenReturn(new Resultado(1,null));
        assertEquals(500,assertThrows(ResponseStatusException.class,()->service.listar(null,Orden.DEUDA,0,20)).getStatusCode().value());
        verify(tx).rollback(status); verify(repo,never()).clientes(any(),any(),any(),anyLong(),anyInt());
    }
    @Test void tramosDebenConciliar() {
        when(repo.totales(any(),any())).thenReturn(new Resultado(0,new Totales(1,new BigDecimal("0.01"),1,BigDecimal.ZERO,ceros)));
        assertThrows(ResponseStatusException.class,()->service.listar(null,Orden.DEUDA,0,20)); verify(tx).rollback(status);
    }
    @Test void clienteInexistente() {
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.guias(1,0,20)).getStatusCode().value()); verify(tx).rollback(status);
    }
    @Test void exteriorYFalloSnapshot() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        assertThrows(IllegalStateException.class,()->service.listar(null,Orden.DEUDA,0,20));
        TransactionSynchronizationManager.setActualTransactionActive(false);
        when(repo.totales(any(),any())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("interno",new java.sql.SQLException("privado","",3952)));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->service.listar(null,Orden.DEUDA,0,20)).getStatusCode().value()); verify(tx).rollback(status);
    }
}
