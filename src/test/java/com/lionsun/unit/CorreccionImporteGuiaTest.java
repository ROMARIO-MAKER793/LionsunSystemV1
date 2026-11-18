package com.lionsun.unit;

import com.lionsun.guias.dto.CorregirImporteGuiaRequest;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.mapper.GuiaMapper;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.service.impl.GuiaServiceImpl;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CorreccionImporteGuiaTest {
 private final com.lionsun.clientes.repository.ClienteRepository clientes=mock(com.lionsun.clientes.repository.ClienteRepository.class);
 @org.junit.jupiter.api.BeforeEach void cuenta() {
  var cliente=new com.lionsun.clientes.entity.Cliente();cliente.setId(10);
  when(clientes.bloquearCuentaLectura(10)).thenReturn(Optional.of(cliente));
  when(ventas.clientePorId(1)).thenReturn(Optional.of(10));
  when(ventas.clientePorNumero("000123")).thenReturn(Optional.of(10));
 }
 final VentaRepository ventas=mock(VentaRepository.class);
 final AjusteRepository ajustes=mock(AjusteRepository.class);
 final GuiaMapper mapper=mock(GuiaMapper.class);
 final GuiaServiceImpl service=new GuiaServiceImpl(ventas,ajustes,clientes,null,null,null,mapper,null,mock(com.lionsun.cobranzas.repository.AplicacionPagoRepository.class),null,null);
 private AjusteRepository.Movimiento movimiento(TipoAjuste tipo,String monto) {
  var row=mock(AjusteRepository.Movimiento.class);
  when(row.getVentaId()).thenReturn(1);when(row.getTipo()).thenReturn(tipo);
  when(row.getMonto()).thenReturn(new BigDecimal(monto));return row;
 }
 @Test void calculaCargosYAbonosSinAlterarInicial() {
  var venta=new Venta();venta.setId(1);var titular=new com.lionsun.clientes.entity.Cliente();titular.setId(10);venta.setCliente(titular);
  when(ventas.findById(1)).thenReturn(Optional.of(venta));
  var rows=List.of(movimiento(TipoAjuste.INICIAL,"100.00"),movimiento(TipoAjuste.CORRECCION_CARGO,"30.00"),movimiento(TipoAjuste.CORRECCION_ABONO,"40.00"));
  when(ajustes.movimientosPorVentas(List.of(1))).thenReturn(rows);
  service.obtener(1);
  verify(mapper).toResponse(venta,new BigDecimal("100.00"),new BigDecimal("90.00"),new BigDecimal("90.00"));
 }
 @Test void rechazaMovimientosCorruptosSinFabricarSaldo() {
  var venta=new Venta();venta.setId(1);var titular=new com.lionsun.clientes.entity.Cliente();titular.setId(10);venta.setCliente(titular);when(ventas.findById(1)).thenReturn(Optional.of(venta));
  var inicial=movimiento(TipoAjuste.INICIAL,"100.00");
  for(var rows:List.of(List.of(inicial,movimiento(TipoAjuste.CORRECCION_ABONO,"100.00")),
      List.of(inicial,movimiento(TipoAjuste.CORRECCION_CARGO,"-1")),
      List.of(inicial,movimiento(TipoAjuste.CORRECCION_CARGO,"1.001")),
      List.of(inicial,movimiento(null,"1")))) {
   when(ajustes.movimientosPorVentas(List.of(1))).thenReturn(rows);
   var ex=assertThrows(ResponseStatusException.class,()->service.obtener(1));
   assertEquals(500,ex.getStatusCode().value());assertNull(ex.getReason());
  }
  verifyNoInteractions(mapper);
 }
 @Test void entradaMonetariaInvalidaNoAccedeAPersistencia() {
  for(String monto:List.of("0","-1","1.001","100000000000000000.00")) {
   var r=new CorregirImporteGuiaRequest(0L,"Correccion",new BigDecimal(monto));
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.corregirImporte(1,"key",r)).getStatusCode().value());
  }
  verifyNoInteractions(ventas,ajustes,mapper);
 }
}
