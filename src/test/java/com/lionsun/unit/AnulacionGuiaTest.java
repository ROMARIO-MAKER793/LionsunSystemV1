package com.lionsun.unit;
import com.lionsun.guias.service.impl.*;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.dto.*;
import com.lionsun.cobranzas.repository.*;
import com.lionsun.cobranzas.service.CreditoConsultaService;
import com.lionsun.cobranzas.dto.CreditoResponse;
import com.lionsun.operaciones.service.EjecutorOperacion;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.identidad.entity.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.function.Function;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AnulacionGuiaTest {
 final VentaRepository ventas=mock(VentaRepository.class);final AjusteRepository ajustes=mock(AjusteRepository.class);
 final com.lionsun.clientes.repository.ClienteRepository clientes=mock(com.lionsun.clientes.repository.ClienteRepository.class);
 final com.lionsun.identidad.repository.UsuarioRepository usuarios=mock(com.lionsun.identidad.repository.UsuarioRepository.class);
 final com.lionsun.guias.service.GuiaService guias=mock(com.lionsun.guias.service.GuiaService.class);
 final CreditoConsultaService credito=mock(CreditoConsultaService.class);final AplicacionPagoRepository apps=mock(AplicacionPagoRepository.class);
 final CompensacionAplicacionRepository comps=mock(CompensacionAplicacionRepository.class);
 final com.lionsun.auditoria.repository.HistorialCambioRepository historial=mock(com.lionsun.auditoria.repository.HistorialCambioRepository.class);
 final EjecutorOperacion ejecutor=mock(EjecutorOperacion.class);
 final AnulacionGuiaServiceImpl service=new AnulacionGuiaServiceImpl(ventas,ajustes,clientes,usuarios,guias,credito,apps,comps,historial,ejecutor);
 @BeforeEach void identidad(){org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("admin","unused"));when(usuarios.findByUsername("admin")).thenReturn(Optional.of(Usuario.builder().id(1).activo(true).rol(RolUsuario.ADMINISTRADOR).build()));}
 @AfterEach void limpiar(){org.springframework.security.core.context.SecurityContextHolder.clearContext();}
 private GuiaResponse guia(String saldo,String vigente){return new GuiaResponse(1,"000001",1,1,LocalDate.of(2026,1,1),1,new BigDecimal("100.00"),new BigDecimal("100.00"),null,OrigenVenta.NUEVA,0L,new BigDecimal(vigente),new BigDecimal(saldo));}
 @ParameterizedTest @ValueSource(strings={"0.00","40.00","100.00"}) void liberaSoloNetoYNeutralizaObligacionCompleta(String valor){ejecutar(new BigDecimal(valor),true);}
 @Test void sinPagosNoCreaCreditoNiCompensaciones(){ejecutar(BigDecimal.ZERO,false);}
 private void ejecutar(BigDecimal neto,boolean antecedente) {
  var cliente=new com.lionsun.clientes.entity.Cliente();cliente.setId(1);var venta=new Venta();venta.setId(1);venta.setCliente(cliente);venta.setNumeroGuia("000001");venta.setVersion(0L);
  when(ventas.clientePorId(1)).thenReturn(Optional.of(1));when(clientes.bloquearCuentaCobro(1)).thenReturn(Optional.of(cliente));when(ventas.lockById(1)).thenReturn(Optional.of(venta));
  when(ejecutor.execute(any(),any(),any(),any(),any(),any())).thenAnswer(i->{var op=new Operacion();op.setId(10);op.setRegistradoEn(Instant.parse("2026-11-18T15:00:00Z"));Function<Operacion,String> f=i.getArgument(5);return f.apply(op);});
  when(guias.bloquearSeleccionParaCobro(1,List.of(1))).thenReturn(List.of(guia(new BigDecimal("100.00").subtract(neto).toPlainString(),"100.00")),List.of(guia("0.00","0.00")));
  var antes=antecedente?new BigDecimal("100.00").subtract(neto):BigDecimal.ZERO;var despues=antes.add(neto);
  var fa=new CreditoResponse.PagoFuente(1,"P",1,1,LocalDate.of(2026,1,1),new BigDecimal("100.00"),neto,antes);
  var fd=new CreditoResponse.PagoFuente(1,"P",1,1,LocalDate.of(2026,1,1),new BigDecimal("100.00"),BigDecimal.ZERO,despues);
  when(credito.disponibilidad(1)).thenReturn(new CreditoConsultaService.Disponibilidad(antes,antecedente?List.of(fa):List.of()),new CreditoConsultaService.Disponibilidad(despues,antecedente?List.of(fd):List.of()));
  if(antecedente){var a=mock(AplicacionPagoRepository.ParaCorreccion.class);when(a.getId()).thenReturn(1);when(a.getPagoId()).thenReturn(1);when(a.getClienteId()).thenReturn(1);when(a.getMonto()).thenReturn(new BigDecimal("100.00"));when(a.getCompensado()).thenReturn(new BigDecimal("100.00").subtract(neto));when(a.getFecha()).thenReturn(LocalDate.of(2026,1,1));when(apps.financierasPorGuia(1)).thenReturn(List.of(a));}
  String recibo=service.anular(1,"clave",new AnularGuiaRequest(0L,"Motivo"));assertTrue(recibo.contains("\"obligacionFinal\":0.00"));
  verify(ajustes).saveAndFlush(argThat(a->a.getTipo()==TipoAjuste.ANULACION && a.getMonto().compareTo(new BigDecimal("100"))==0));
  if(neto.signum()==0)verifyNoInteractions(comps);else verify(comps).saveAndFlush(argThat(c->c.getMonto().compareTo(neto)==0));
  verify(historial).saveAndFlush(any());assertEquals(10,venta.getOperacionAnulacionId());
 }
 @Test void motivoYVersionInvalidosNoReservan(){for(var r:List.of(new AnularGuiaRequest(0L," "),new AnularGuiaRequest(-1L,"Motivo")))assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.anular(1,"k",r));verifyNoInteractions(ejecutor);}
 @Test void ceroRequiereReferenciaYCierreCoherentes(){
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->ValidacionCierreGuia.validar(null,BigDecimal.ZERO,BigDecimal.ZERO,null));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->ValidacionCierreGuia.validar(10,BigDecimal.ZERO,BigDecimal.ZERO,null));
  var c=mock(AjusteRepository.Cierre.class);when(c.getOperacionId()).thenReturn(10);when(c.getReferenciaId()).thenReturn(10);when(c.getTipoOperacion()).thenReturn("ANULAR_GUIA");when(c.getFecha()).thenReturn(LocalDate.of(2026,1,1));
  assertDoesNotThrow(()->ValidacionCierreGuia.validar(10,BigDecimal.ZERO,BigDecimal.ZERO,c));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->ValidacionCierreGuia.validar(10,BigDecimal.ZERO,BigDecimal.ONE,c));
 }
}
