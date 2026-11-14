package com.lionsun.unit;
import com.lionsun.cobranzas.repository.AplicacionPagoRepository;
import com.lionsun.guias.dto.CorregirImporteGuiaRequest;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.mapper.GuiaMapper;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.service.impl.GuiaServiceImpl;
import com.lionsun.identidad.entity.*;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.service.EjecutorOperacion;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SaldoCobranzaTest {
 @Test void descuentaAplicacionesSinConfundirDeudaYSaldo() {
  var ventas=mock(VentaRepository.class);var ajustes=mock(AjusteRepository.class);
  var aplicaciones=mock(AplicacionPagoRepository.class);var mapper=mock(GuiaMapper.class);
  var clientes=mock(com.lionsun.clientes.repository.ClienteRepository.class); var service=new GuiaServiceImpl(ventas,ajustes,clientes,null,null,null,mapper,null,aplicaciones);
  var titular=new com.lionsun.clientes.entity.Cliente();titular.setId(10);when(clientes.bloquearCuentaLectura(10)).thenReturn(Optional.of(titular));when(ventas.clientePorId(1)).thenReturn(Optional.of(10));var venta=new Venta();venta.setId(1);venta.setCliente(titular);when(ventas.findById(1)).thenReturn(Optional.of(venta));
  var inicial=mock(AjusteRepository.Movimiento.class);when(inicial.getVentaId()).thenReturn(1);
  when(inicial.getTipo()).thenReturn(TipoAjuste.INICIAL);when(inicial.getMonto()).thenReturn(new BigDecimal("100.00"));
  when(ajustes.movimientosPorVentas(List.of(1))).thenReturn(List.of(inicial));
  var total=mock(AplicacionPagoRepository.Total.class);when(total.getVentaId()).thenReturn(1);when(total.getMonto()).thenReturn(new BigDecimal("40.00"));
  when(aplicaciones.totalesPorVentas(List.of(1))).thenReturn(List.of(total));
  service.obtener(1);
  verify(mapper).toResponse(venta,new BigDecimal("100.00"),new BigDecimal("100.00"),new BigDecimal("60.00"));
  when(total.getMonto()).thenReturn(new BigDecimal("101.00"));
  assertEquals(500,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());
 }
 @Test void antecedenteHistoricoBloqueaSinConsultarAplicadoNeto() {
  var ventas=mock(VentaRepository.class);var aplicaciones=mock(AplicacionPagoRepository.class);
  var usuarios=mock(UsuarioRepository.class);var ejecutor=mock(EjecutorOperacion.class);
  var clientes=mock(com.lionsun.clientes.repository.ClienteRepository.class); var service=new GuiaServiceImpl(ventas,null,clientes,usuarios,null,ejecutor,null,null,aplicaciones);
  var titular=new com.lionsun.clientes.entity.Cliente();titular.setId(10);when(clientes.bloquearCuentaLectura(10)).thenReturn(Optional.of(titular));when(ventas.clientePorId(1)).thenReturn(Optional.of(10));var venta=new Venta();venta.setId(1);venta.setCliente(titular);when(ventas.lockById(1)).thenReturn(Optional.of(venta));
  when(aplicaciones.existsByVentaId(1)).thenReturn(true);
  when(ejecutor.execute(any(),any(),any(),any(),any(),any())).thenAnswer(inv-> {
   Function<Operacion,String> effects=inv.getArgument(5);return effects.apply(new Operacion());
  });
  SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("actor","unused"));
  try {
   for(RolUsuario rol:List.of(RolUsuario.VENDEDOR,RolUsuario.ADMINISTRADOR)) {
    var actor=Usuario.builder().id(3).username("actor").activo(true).rol(rol).build();venta.setVendedor(actor);venta.setVersion(0L);
    when(usuarios.findByUsername("actor")).thenReturn(Optional.of(actor));
    assertEquals(409,assertThrows(ResponseStatusException.class,()->service.corregirImporte(1,"key",new CorregirImporteGuiaRequest(0L,"Motivo",BigDecimal.TEN))).getStatusCode().value());
   }
   verify(aplicaciones,never()).totalesPorVentas(any());
  } finally {SecurityContextHolder.clearContext();}
 }
}