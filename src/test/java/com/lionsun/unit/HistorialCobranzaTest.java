package com.lionsun.unit;
import com.lionsun.cobranzas.repository.*;
import com.lionsun.cobranzas.service.impl.CobranzaConsultaServiceImpl;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.entity.Cliente;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.SliceImpl;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class HistorialCobranzaTest {
 final CobranzaRepository cob=mock(CobranzaRepository.class);final PagoRepository pagos=mock(PagoRepository.class);
 final AplicacionPagoRepository apps=mock(AplicacionPagoRepository.class);final ClienteRepository clientes=mock(ClienteRepository.class);
 final CobranzaConsultaServiceImpl service=new CobranzaConsultaServiceImpl(cob,pagos,apps,clientes,mock(ReversionPagoRepository.class),mock(CompensacionAplicacionRepository.class),mock(com.lionsun.cobranzas.service.CreditoConsultaService.class));
 @Test void invalidosNoConsultan() {
  for(int[] p:new int[][]{{-1,20},{0,0},{0,101}})assertEquals(400,assertThrows(ResponseStatusException.class,()->service.listar(1,p[0],p[1])).getStatusCode().value());
  verifyNoInteractions(cob,pagos,apps,clientes);
 }
 @Test void vacioYNoEncontrado() {
  assertEquals(404,assertThrows(ResponseStatusException.class,()->service.listar(1,0,20)).getStatusCode().value());
  assertEquals(404,assertThrows(ResponseStatusException.class,()->service.obtener(1)).getStatusCode().value());
  when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new Cliente()));when(cob.historial(eq(1),any())).thenReturn(new SliceImpl<>(List.of()));
  assertTrue(service.listar(1,0,20).content().isEmpty());verifyNoInteractions(pagos,apps);
 }
 @Test void cardinalidadInesperadaNoEscogePrimerPago() {
  when(clientes.bloquearCuentaLectura(1)).thenReturn(Optional.of(new Cliente()));
  var cab=mock(CobranzaRepository.Cabecera.class);when(cab.getId()).thenReturn(2);
  when(cob.historial(eq(1),any())).thenReturn(new SliceImpl<>(List.of(cab)));
  var pago=mock(PagoRepository.Consulta.class);when(pago.getCobranzaId()).thenReturn(2);
  for(var filas:List.of(List.<PagoRepository.Consulta>of(),List.of(pago,pago))) {
   when(pagos.consultarPorCobranzas(List.of(2))).thenReturn(filas);
   assertEquals(500,assertThrows(ResponseStatusException.class,()->service.listar(1,0,20)).getStatusCode().value());
  }
  verifyNoInteractions(apps);
 }
}
