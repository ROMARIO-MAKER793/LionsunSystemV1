package com.lionsun.unit;
import com.lionsun.operaciones.repository.MovimientosGuiasClienteRepository;
import com.lionsun.operaciones.repository.MovimientosGuiasClienteRepository.*;
import com.lionsun.operaciones.service.impl.MovimientosGuiasClienteServiceImpl;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class MovimientosGuiasClienteTest {
    private final MovimientosGuiasClienteRepository repo=mock(MovimientosGuiasClienteRepository.class);
    private final PlatformTransactionManager tx=mock(PlatformTransactionManager.class);
    private final TransactionStatus status=mock(TransactionStatus.class);
    private final Clock clock=Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"),ZoneOffset.UTC);
    private final MovimientosGuiasClienteServiceImpl service=new MovimientosGuiasClienteServiceImpl(repo,tx,clock);
    @BeforeEach void preparar() {
        when(tx.getTransaction(any())).thenReturn(status); when(repo.existeCliente(1)).thenReturn(true);
        when(repo.resumen(anyInt(),any())).thenReturn(new Resumen(0,0));
        when(repo.movimientos(anyInt(),any(),anyLong(),anyInt())).thenReturn(List.of());
    }
    @AfterEach void limpiar() { TransactionSynchronizationManager.clear(); }
    @ParameterizedTest @CsvSource({"INICIAL,10.01","CORRECCION_CARGO,10.01","CORRECCION_ABONO,-10.01","ANULACION,-10.01"})
    void signosYMetadatos(String tipo,String esperado) {
        when(repo.resumen(1,null)).thenReturn(new Resumen(0,3));
        when(repo.movimientos(1,null,1L,1)).thenReturn(List.of(new Fila(3,tipo,2,"000123",new BigDecimal("10.01"),LocalDate.of(2026,1,1),5,"OPERACION",1,7,"Actor",clock.instant(),null)));
        var r=service.listar(1,null,1,1); var f=r.movimientos().contenido().getFirst();
        assertEquals(new BigDecimal(esperado),f.variacionObligacion()); assertEquals("000123",f.numeroGuia()); assertEquals(7,f.actor().id());
        assertEquals(3,r.movimientos().totalElementos()); assertTrue(r.movimientos().hasNext()); assertEquals(clock.instant(),r.consultadoEn());
        verify(tx).getTransaction(argThat(d->d.getIsolationLevel()==4096 && d.isReadOnly())); verify(tx).commit(status);
    }
    @Test void parametros() {
        assertThrows(ResponseStatusException.class,()->service.listar(null,null,0,20));
        assertThrows(ResponseStatusException.class,()->service.listar(0,null,0,20));
        assertThrows(ResponseStatusException.class,()->service.listar(1,0,0,20));
        assertThrows(ResponseStatusException.class,()->service.listar(1,null,-1,20));
        assertThrows(ResponseStatusException.class,()->service.listar(1,null,0,0));
        assertThrows(ResponseStatusException.class,()->service.listar(1,null,0,101)); verifyNoInteractions(tx);
    }
    @Test void inexistenteYVacio() {
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.listar(2,null,0,20)).getStatusCode().value());
        var r=service.listar(1,99,100,20); assertTrue(r.movimientos().contenido().isEmpty()); assertEquals(0,r.movimientos().totalPaginas());
    }
    @Test void integridadAntesDePagina() {
        when(repo.resumen(1,null)).thenReturn(new Resumen(1,8));
        assertEquals(500,assertThrows(ResponseStatusException.class,()->service.listar(1,null,100,20)).getStatusCode().value());
        verify(tx).rollback(status); verify(repo,never()).movimientos(anyInt(),any(),anyLong(),anyInt());
    }
    @Test void centavosNoSeRedondean() {
        when(repo.movimientos(1,null,0L,20)).thenReturn(List.of(new Fila(1,"INICIAL",2,"000123",new BigDecimal("0.001"),LocalDate.of(2026,1,1),5,"REGISTRAR_GUIA",1,7,"Actor",clock.instant(),null)));
        assertThrows(ResponseStatusException.class,()->service.listar(1,null,0,20)); verify(tx).rollback(status);
    }
    @Test void exteriorYSnapshotSinFallback() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        assertThrows(IllegalStateException.class,()->service.listar(1,null,0,20)); TransactionSynchronizationManager.setActualTransactionActive(false);
        when(repo.resumen(1,null)).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("interno",new java.sql.SQLException("privado","",3952)));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->service.listar(1,null,0,20)).getStatusCode().value()); verify(tx).rollback(status);
    }
}
