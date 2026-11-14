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
 final GuiaServiceImpl service=new GuiaServiceImpl(ventas,ajustes,clientes,null,null,null,mapper,null,null);
 @Test void paginacionInvalida() {
  for(int[] p:new int[][]{{-1,20},{0,0},{0,-1},{0,101}})
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.listarPorCliente(1,p[0],p[1])).getStatusCode().value());
  verifyNoInteractions(ventas,clientes,ajustes);
 }
 @Test void clienteInexistenteYVacio() {
  assertEquals(404,assertThrows(ResponseStatusException.class,()->service.listarPorCliente(1,0,20)).getStatusCode().value());
  when(clientes.existsById(1)).thenReturn(true);
  when(ventas.findByClienteId(eq(1),any())).thenReturn(new SliceImpl<>(List.of()));
  assertTrue(service.listarPorCliente(1,0,20).content().isEmpty());
  verifyNoInteractions(ajustes);
 }
 @Test void inicialAusenteODuplicado() {
  when(clientes.existsById(1)).thenReturn(true);
  var venta=new Venta();venta.setId(8);
  when(ventas.findByClienteId(eq(1),any())).thenReturn(new SliceImpl<>(List.of(venta)));
  var inicial=mock(AjusteRepository.ImporteInicial.class);
  when(inicial.getVentaId()).thenReturn(8);when(inicial.getMonto()).thenReturn(BigDecimal.TEN);
  for(var rows:List.of(List.<AjusteRepository.ImporteInicial>of(),List.of(inicial,inicial))) {
   when(ajustes.importesPorVentasYTipo(List.of(8),TipoAjuste.INICIAL)).thenReturn(rows);
   assertEquals(500,assertThrows(ResponseStatusException.class,()->service.listarPorCliente(1,0,20)).getStatusCode().value());
  }
 }
 @Test void consultaInicialEnBloqueYOrdenEstable() {
  when(clientes.existsById(1)).thenReturn(true);
  var a=new Venta();a.setId(8);var b=new Venta();b.setId(7);
  var pageable=PageRequest.of(0,20,Sort.by(Sort.Order.desc("fechaEntrega"),Sort.Order.desc("id")));
  when(ventas.findByClienteId(1,pageable)).thenReturn(new SliceImpl<>(List.of(a,b),pageable,true));
  var rows=new ArrayList<AjusteRepository.ImporteInicial>();
  for(int id:List.of(8,7)) {
   var row=mock(AjusteRepository.ImporteInicial.class);when(row.getVentaId()).thenReturn(id);when(row.getMonto()).thenReturn(BigDecimal.TEN);rows.add(row);
  }
  when(ajustes.importesPorVentasYTipo(List.of(8,7),TipoAjuste.INICIAL)).thenReturn(rows);
  assertTrue(service.listarPorCliente(1,0,20).hasNext());
  verify(ajustes).importesPorVentasYTipo(List.of(8,7),TipoAjuste.INICIAL);
  verifyNoMoreInteractions(ajustes);
 }
}
