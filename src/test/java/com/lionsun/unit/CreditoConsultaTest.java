package com.lionsun.unit;

import com.lionsun.clientes.entity.Cliente;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.cobranzas.repository.PagoRepository;
import com.lionsun.cobranzas.service.impl.CreditoConsultaServiceImpl;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CreditoConsultaTest {
    final ClienteRepository clientes = mock(ClienteRepository.class);
    final PagoRepository pagos = mock(PagoRepository.class);
    final CreditoConsultaServiceImpl service = new CreditoConsultaServiceImpl(clientes, pagos);

    private PagoRepository.Credito pago(String monto, String aplicado, int revertido) {
        var p = mock(PagoRepository.Credito.class);
        when(p.getMonto()).thenReturn(new BigDecimal(monto));
        when(p.getAplicadoNeto()).thenReturn(new BigDecimal(aplicado));
        when(p.getRevertido()).thenReturn(revertido);
        when(p.getInvalido()).thenReturn(0);
        return p;
    }

    private void cliente() {
        when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new Cliente()));
    }

    @Test void parametrosInvalidosNoConsultan() {
        for (int[] pagina : new int[][]{{-1,20},{0,0},{0,101}}) {
            assertEquals(400, assertThrows(ResponseStatusException.class,
                    () -> service.obtener(1,pagina[0],pagina[1])).getStatusCode().value());
            assertEquals(400, assertThrows(ResponseStatusException.class,
                    () -> service.movimientos(1,pagina[0],pagina[1])).getStatusCode().value());
        }
        verifyNoInteractions(clientes,pagos);
    }

    @Test void inexistenteNoConsultaPagos() {
        assertEquals(404,assertThrows(ResponseStatusException.class,() -> service.total(1)).getStatusCode().value());
        verifyNoInteractions(pagos);
    }

    @Test void vacioAplicadoYRevertidoDanCero() {
        cliente();
        assertEquals(new BigDecimal("0.00"),service.total(1));
        var filas = List.of(pago("100","100",0),pago("100","0",1));
        when(pagos.creditoPorCliente(1)).thenReturn(filas);
        var r = service.obtener(1,0,20);
        assertEquals(new BigDecimal("0.00"),r.creditoDisponibleTotal());
        assertTrue(r.content().isEmpty());
    }

    @Test void totalIndependienteDePaginaYCentavosExactos() {
        cliente();
        var filas = List.of(pago("100.25","25.10",0),pago("50.00","0",0));
        when(pagos.creditoPorCliente(1)).thenReturn(filas);
        var primera = service.obtener(1,0,1);
        assertEquals(new BigDecimal("125.15"),primera.creditoDisponibleTotal());
        assertEquals(new BigDecimal("75.15"),primera.content().getFirst().disponible());
        assertTrue(primera.hasNext());
        var segunda = service.obtener(1,1,1);
        assertEquals(new BigDecimal("50.00"),segunda.content().getFirst().disponible());
        assertFalse(segunda.hasNext());
        var fuera = service.obtener(1,Integer.MAX_VALUE,100);
        assertEquals(primera.creditoDisponibleTotal(),fuera.creditoDisponibleTotal());
        assertTrue(fuera.content().isEmpty());
    }

    @Test void inconsistenciaFueraDePaginaNoSeOculta() {
        cliente();
        for (var invalido : List.of(pago("0","0",0),pago("1","2",0),pago("1","-1",0),
                pago("1","0.01",1),pago("1.001","0",0),pago("1","0",2))) {
            when(pagos.creditoPorCliente(1)).thenReturn(List.of(invalido));
            assertEquals(500,assertThrows(ResponseStatusException.class,
                    () -> service.obtener(1,100,1)).getStatusCode().value());
            assertEquals(500,assertThrows(ResponseStatusException.class,
                    () -> service.movimientos(1,100,1)).getStatusCode().value());
        }
        var sobrecompensado = pago("100","20",0);
        when(sobrecompensado.getInvalido()).thenReturn(1);
        when(pagos.creditoPorCliente(1)).thenReturn(List.of(sobrecompensado));
        assertEquals(500,assertThrows(ResponseStatusException.class,() -> service.total(1)).getStatusCode().value());
        verify(pagos,never()).movimientosCredito(anyInt(),anyLong(),anyInt());
    }
}
