package com.lionsun.unit;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.mapper.GuiaMapper;
import com.lionsun.guias.service.impl.GuiaServiceImpl;
import com.lionsun.clientes.repository.ClienteRepository;
import org.springframework.data.domain.*;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.math.BigDecimal;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class GuiaListadoTest {
 final VentaRepository ventas=mock(VentaRepository.class);
 final AjusteRepository ajustes=mock(AjusteRepository.class);
 final ClienteRepository clientes=mock(ClienteRepository.class);
 final GuiaMapper mapper=mock(GuiaMapper.class);
 final GuiaServiceImpl service=new GuiaServiceImpl(ventas,ajustes,clientes,null,null,null,mapper,null,mock(com.lionsun.cobranzas.repository.AplicacionPagoRepository.class),null,null);
 @Test void paginacionInvalida() {
  for(int[] p:new int[][]{{-1,20},{0,0},{0,-1},{0,101}})
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.listarPorCliente(1,p[0],p[1])).getStatusCode().value());
  verifyNoInteractions(ventas,clientes,ajustes);
 }
 @Test void clienteInexistenteYVacio() {
  assertEquals(404,assertThrows(ResponseStatusException.class,()->service.listarPorCliente(1,0,20)).getStatusCode().value());
  when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new com.lionsun.clientes.entity.Cliente()));
  when(ventas.findByClienteId(eq(1),any())).thenReturn(new SliceImpl<>(List.of()));
  assertTrue(service.listarPorCliente(1,0,20).content().isEmpty());
  verifyNoInteractions(ajustes);
 }
 @Test void inicialAusenteODuplicado() {
  when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new com.lionsun.clientes.entity.Cliente()));
  var venta=new Venta();venta.setId(8);
  when(ventas.findByClienteId(eq(1),any())).thenReturn(new SliceImpl<>(List.of(venta)));
  var inicial=mock(AjusteRepository.Movimiento.class);
  when(inicial.getTipo()).thenReturn(TipoAjuste.INICIAL);
  when(inicial.getVentaId()).thenReturn(8);when(inicial.getMonto()).thenReturn(BigDecimal.TEN);
  for(var rows:List.of(List.<AjusteRepository.Movimiento>of(),List.of(inicial,inicial))) {
   when(ajustes.movimientosPorVentas(List.of(8))).thenReturn(rows);
   assertEquals(500,assertThrows(ResponseStatusException.class,()->service.listarPorCliente(1,0,20)).getStatusCode().value());
  }
 }
 @Test void consultaInicialEnBloqueYOrdenEstable() {
  when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new com.lionsun.clientes.entity.Cliente()));
  var a=new Venta();a.setId(8);var b=new Venta();b.setId(7);
  var pageable=PageRequest.of(0,20,Sort.by(Sort.Order.desc("fechaEntrega"),Sort.Order.desc("id")));
  when(ventas.findByClienteId(1,pageable)).thenReturn(new SliceImpl<>(List.of(a,b),pageable,true));
  var rows=new ArrayList<AjusteRepository.Movimiento>();
  for(int id:List.of(8,7)) {
   var row=mock(AjusteRepository.Movimiento.class);when(row.getTipo()).thenReturn(TipoAjuste.INICIAL);when(row.getVentaId()).thenReturn(id);when(row.getMonto()).thenReturn(BigDecimal.TEN);rows.add(row);
  }
  when(ajustes.movimientosPorVentas(List.of(8,7))).thenReturn(rows);
  assertTrue(service.listarPorCliente(1,0,20).hasNext());
  verify(ajustes).movimientosPorVentas(List.of(8,7));
  verify(ajustes).cierresPorGuias(List.of(8,7));
  verifyNoMoreInteractions(ajustes);
 }
}
