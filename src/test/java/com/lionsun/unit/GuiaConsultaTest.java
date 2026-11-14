package com.lionsun.unit;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.mapper.GuiaMapper;
import com.lionsun.guias.service.impl.GuiaServiceImpl;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GuiaConsultaTest {
 private final VentaRepository ventas=mock(VentaRepository.class);
 private final AjusteRepository ajustes=mock(AjusteRepository.class);
 private final GuiaMapper mapper=mock(GuiaMapper.class);
 private final GuiaServiceImpl service=new GuiaServiceImpl(ventas,ajustes,null,null,null,null,mapper,null,mock(com.lionsun.cobranzas.repository.AplicacionPagoRepository.class));
 private AjusteRepository.Movimiento movimiento(BigDecimal monto) {
  var row=mock(AjusteRepository.Movimiento.class);when(row.getVentaId()).thenReturn(1);
  when(row.getTipo()).thenReturn(TipoAjuste.INICIAL);when(row.getMonto()).thenReturn(monto);return row;
 }
 @Test void numeroInvalidoNoConsultaPersistencia() {
  for(String numero:new String[]{null,"123","000123 ","１２３４５６"})
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.buscarPorNumero(numero)).getStatusCode().value());
  verifyNoInteractions(ventas,ajustes,mapper);
 }
 @Test void inexistenciaEs404() {
  when(ventas.findById(1)).thenReturn(Optional.empty());
  when(ventas.findByNumeroGuia("000123")).thenReturn(Optional.empty());
  assertEquals(404,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());
  assertEquals(404,assertThrows(ResponseStatusException.class,()->service.buscarPorNumero("000123")).getStatusCode().value());
  verifyNoInteractions(ajustes,mapper);
 }
 @Test void inicialAusenteODuplicadoEs500SinDetalles() {
  var venta=new Venta();venta.setId(1);
  when(ventas.findById(1)).thenReturn(Optional.of(venta));
  for(var importes:List.of(List.<BigDecimal>of(),List.of(BigDecimal.ONE,BigDecimal.TEN))) {
   var rows=importes.stream().map(this::movimiento).toList();
   when(ajustes.movimientosPorVentas(List.of(1))).thenReturn(rows);
   var exception=assertThrows(ResponseStatusException.class,()->service.obtener(1));
   assertEquals(500,exception.getStatusCode().value()); assertNull(exception.getReason());
  }
  verifyNoInteractions(mapper);
 }
 @Test void importeProvieneDelInicialPorAmbasRutas() {
  var venta=new Venta();venta.setId(1);
  when(ventas.findById(1)).thenReturn(Optional.of(venta));
  when(ventas.findByNumeroGuia("000123")).thenReturn(Optional.of(venta));
  var importe=new BigDecimal("123.45");
  var row=movimiento(importe);
  when(ajustes.movimientosPorVentas(List.of(1))).thenReturn(List.of(row));
  service.obtener(1);service.buscarPorNumero("000123");
  verify(mapper,times(2)).toResponse(venta,importe,importe,importe);
 }
}
