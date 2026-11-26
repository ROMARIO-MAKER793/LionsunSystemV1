package com.lionsun.unit;

import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.cobranzas.dto.*;
import com.lionsun.cobranzas.entity.AplicacionPago;
import com.lionsun.cobranzas.repository.AplicacionPagoRepository;
import com.lionsun.cobranzas.service.CreditoConsultaService;
import com.lionsun.cobranzas.service.impl.AplicacionCreditoServiceImpl;
import com.lionsun.guias.dto.GuiaResponse;
import com.lionsun.guias.service.GuiaService;
import com.lionsun.identidad.entity.Usuario;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.service.EjecutorOperacion;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AplicacionCreditoTest {
 final ClienteRepository clientes=mock(ClienteRepository.class);
 final CreditoConsultaService credito=mock(CreditoConsultaService.class);
 final GuiaService guias=mock(GuiaService.class);
 final UsuarioRepository usuarios=mock(UsuarioRepository.class);
 final AplicacionPagoRepository aplicaciones=mock(AplicacionPagoRepository.class);
 final HistorialCambioRepository historial=mock(HistorialCambioRepository.class);
 final EjecutorOperacion ejecutor=mock(EjecutorOperacion.class);
 final AplicacionCreditoServiceImpl service=new AplicacionCreditoServiceImpl(clientes,credito,guias,usuarios,aplicaciones,historial,ejecutor);
 @BeforeEach void actor() {
  SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("actor","unused"));
  when(usuarios.findByUsername("actor")).thenReturn(Optional.of(Usuario.builder().id(1).activo(true).build()));
 }
 @AfterEach void limpiar() {SecurityContextHolder.clearContext();}
 private AplicarCreditoRequest request(String monto) {return new AplicarCreditoRequest(7,new BigDecimal(monto)," Motivo ");}
 private void efectos() {
  when(ejecutor.execute(any(),any(),any(),any(),any(),any())).thenAnswer(inv->{
   var op=new Operacion();op.setId(20);op.setRegistradoEn(Instant.parse("2026-11-17T03:00:00Z"));
   Function<Operacion,String> f=inv.getArgument(5);return f.apply(op);
  });
  when(clientes.bloquearCuentaCobro(1)).thenReturn(Optional.of(new Cliente()));
 }
 @Test void dineroInvalidoNoReservaOperacion() {
  for(String m:List.of("0","-1","0.001","100000000000000000.00"))
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.aplicar(1,"key",request(m))).getStatusCode().value());
  assertEquals(400,assertThrows(ResponseStatusException.class,()->service.aplicar(1,"key",new AplicarCreditoRequest(7,BigDecimal.ONE,"  "))).getStatusCode().value());
  verifyNoInteractions(ejecutor,clientes,credito,aplicaciones);
 }
 @Test void replayNoConsultaEstadoYHuellaNormalizada() {
  when(ejecutor.execute(any(),any(),any(),any(),any(),any())).thenReturn("recibo-original");
  assertEquals("recibo-original",service.aplicar(1,"key",request("1.0")));
  service.aplicar(1,"key",new AplicarCreditoRequest(7,new BigDecimal("1.00"),"Motivo"));
  var hashes=ArgumentCaptor.forClass(byte[].class);
  verify(ejecutor,times(2)).execute(eq(1),eq("APLICAR_CREDITO"),eq("key"),hashes.capture(),eq("Motivo"),any());
  assertArrayEquals(hashes.getAllValues().get(0),hashes.getAllValues().get(1));
  verifyNoInteractions(clientes,credito,guias,aplicaciones,historial);
 }
 @Test void insuficienteNoAplicaParcialmente() {
  efectos();var guia=mock(GuiaResponse.class);
  when(guia.fechaEntrega()).thenReturn(LocalDate.of(2026,1,1));when(guia.saldoPendiente()).thenReturn(BigDecimal.TEN);
  when(guias.bloquearSeleccionParaCobro(1,List.of(7))).thenReturn(List.of(guia));
  when(credito.disponibilidad(1)).thenReturn(new CreditoConsultaService.Disponibilidad(new BigDecimal("0.50"),List.of()));
  assertEquals(409,assertThrows(ResponseStatusException.class,()->service.aplicar(1,"key",request("1"))).getStatusCode().value());
  verifyNoInteractions(aplicaciones,historial);
 }
 @Test void usaMasDeCienFuentesConCentavosYSecuenciaGlobal() {
  efectos();ReflectionTestUtils.setField(service,"em",mock(EntityManager.class));
  var antes=mock(GuiaResponse.class);var despues=mock(GuiaResponse.class);
  when(antes.operacionAnulacionId()).thenReturn(null); // Guía vigente: Mockito devuelve 0 para Integer si no se configura.
  when(antes.fechaEntrega()).thenReturn(LocalDate.of(2026,1,1));when(antes.saldoPendiente()).thenReturn(new BigDecimal("10.00"));
  when(despues.saldoPendiente()).thenReturn(new BigDecimal("8.99"));
  when(guias.bloquearSeleccionParaCobro(1,List.of(7))).thenReturn(List.of(antes),List.of(despues));
  var fuentes=new ArrayList<CreditoResponse.PagoFuente>();
  for(int i=1;i<=101;i++)fuentes.add(new CreditoResponse.PagoFuente(i,"P"+i,i,i,LocalDate.of(2026,1,1),new BigDecimal("0.01"),new BigDecimal("0.00"),new BigDecimal("0.01")));
  when(credito.disponibilidad(1)).thenReturn(new CreditoConsultaService.Disponibilidad(new BigDecimal("1.01"),fuentes));
  when(credito.total(1)).thenReturn(new BigDecimal("0.00"));
  String recibo=service.aplicar(1,"key",request("1.01"));
  assertTrue(recibo.contains("\"fechaEfectiva\":\"2026-11-16\""));
  var captor=ArgumentCaptor.forClass(AplicacionPago.class);verify(aplicaciones,times(101)).saveAndFlush(captor.capture());
  assertEquals(new BigDecimal("1.01"),captor.getAllValues().stream().map(AplicacionPago::getMontoAplicado).reduce(new BigDecimal("0.00"),BigDecimal::add));
  assertEquals(101,captor.getAllValues().getLast().getSecuencia());
 }
}
