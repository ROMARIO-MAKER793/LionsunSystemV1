package com.lionsun.unit;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.clientes.service.impl.EstadoCuentaServiceImpl;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.entity.Venta;
import com.lionsun.cobranzas.repository.*;
import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class EstadoCuentaTest {
 final ClienteRepository clientes=mock(ClienteRepository.class);final VentaRepository ventas=mock(VentaRepository.class);
 final AjusteRepository ajustes=mock(AjusteRepository.class);final AplicacionPagoRepository apps=mock(AplicacionPagoRepository.class);final PagoRepository pagos=mock(PagoRepository.class);
 final EstadoCuentaServiceImpl service=new EstadoCuentaServiceImpl(clientes,ventas,ajustes,apps,pagos,
  new com.lionsun.cobranzas.service.impl.CreditoConsultaServiceImpl(clientes,pagos));
 @Test void inexistente(){assertEquals(404,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());verifyNoInteractions(ventas,ajustes,apps,pagos);}
 @Test void vacio(){when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new Cliente()));var r=service.obtener(1);assertEquals(new BigDecimal("0.00"),r.deudaPendienteTotal());assertNull(r.ultimoPago());}
 @Test void inconsistenciasNoSeOcultan(){
  when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new Cliente()));var g=new Venta();g.setId(2);when(ventas.bloquearParaEstadoCuenta(1)).thenReturn(List.of(g));
  var a=mock(AjusteRepository.ResumenCuenta.class);when(a.getVentaId()).thenReturn(2);when(a.getVigente()).thenReturn(new BigDecimal("100.00"));when(ajustes.resumenCuenta(1)).thenReturn(List.of(a));
  for(long n:List.of(0L,2L)){when(a.getIniciales()).thenReturn(n);assertEquals(500,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());}
  when(a.getIniciales()).thenReturn(1L);
  var ap=mock(AplicacionPagoRepository.Total.class);when(ap.getVentaId()).thenReturn(2);when(apps.totalesPorCliente(1)).thenReturn(List.of(ap));
  for(String monto:List.of("-1","101")){when(ap.getMonto()).thenReturn(new BigDecimal(monto));assertEquals(500,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());}
  when(apps.totalesPorCliente(1)).thenReturn(List.of());when(a.getVigente()).thenReturn(BigDecimal.ZERO);assertEquals(500,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());
 }
}
