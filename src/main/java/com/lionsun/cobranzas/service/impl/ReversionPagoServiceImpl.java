package com.lionsun.cobranzas.service.impl;
import com.lionsun.cobranzas.dto.*;
import com.lionsun.cobranzas.entity.*;
import com.lionsun.cobranzas.repository.*;
import com.lionsun.cobranzas.service.ReversionPagoService;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.guias.service.GuiaService;
import com.lionsun.operaciones.service.*;
import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ReversionPagoServiceImpl implements ReversionPagoService {
 private final PagoRepository pagos;
 private final AplicacionPagoRepository aplicaciones;
 private final ReversionPagoRepository reversiones;
 private final CompensacionAplicacionRepository compensaciones;
 private final ClienteRepository clientes;
 private final UsuarioRepository usuarios;
 private final GuiaService guias;
 private final HistorialCambioRepository historial;
 private final EjecutorOperacion ejecutor;
 private final com.lionsun.cobranzas.service.CreditoConsultaService credito;
 @PersistenceContext private EntityManager em;
 private final JsonMapper json=JsonMapper.builder().build();
 @Override public String revertir(Integer pagoId,String key,RevertirPagoRequest request) {
  String motivo=request==null?null:ComandoCanonico.text(request.motivo());
  if(pagoId==null || pagoId<=0 || motivo==null || motivo.length()>1000) throw error(HttpStatus.BAD_REQUEST);
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
   .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->error(HttpStatus.UNAUTHORIZED));
  return ejecutor.execute(actor.getId(),"REVERTIR_PAGO",key,ComandoCanonico.hash("REVERTIR_PAGO",pagoId,motivo),motivo,op->{
   // Descubrimiento escalar sin retener locks de pago antes de la puerta del cliente.
   Integer clienteId=pagos.clientePorId(pagoId).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   clientes.bloquearCuentaCobro(clienteId).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   var pago=pagos.findById(pagoId).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   if(!clienteId.equals(pago.getCobranza().getCliente().getId())) throw error(HttpStatus.CONFLICT);
   if(reversiones.existsByPagoId(pagoId)) throw error(HttpStatus.CONFLICT);
   var originales=aplicaciones.financierasPorPago(pagoId);
   credito.total(clienteId); // Valida netos por aplicación/pago y disponible bajo la puerta X.
   var ids=originales.stream().map(AplicacionPagoRepository.Financiera::getGuiaId).distinct().sorted().toList();
   var antes=guias.bloquearSeleccionParaCobro(clienteId,ids);
   var liberado=new HashMap<Integer,BigDecimal>();
   for(var c:compensaciones.compensadoPorPago(pagoId)) liberado.put(c.getAplicacionId(),c.getMonto());
   var netos=new HashMap<Integer,BigDecimal>();
   LocalDate fecha=op.getRegistradoEn().atZone(ZoneId.of("America/Lima")).toLocalDate();
   BigDecimal suma=new BigDecimal("0.00");
   for(var a:originales) {
    if(a.getMonto()==null || a.getMonto().signum()<=0 || a.getFecha().isAfter(fecha)) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
    var neto=a.getMonto().subtract(liberado.getOrDefault(a.getId(),BigDecimal.ZERO));
    if(neto.signum()<0) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
    netos.put(a.getId(),neto);suma=suma.add(neto);
   }
   if(suma.compareTo(pago.getMonto())>0 || pago.getFechaPago().isAfter(fecha)) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   var saldos=new HashMap<Integer,BigDecimal>();antes.forEach(g->saldos.put(g.id(),g.saldoPendiente()));
   for(Integer id:ids) em.lock(em.getReference(com.lionsun.guias.entity.Venta.class,id),LockModeType.PESSIMISTIC_FORCE_INCREMENT);
   var reversion=new ReversionPago();reversion.setPagoId(pagoId);reversion.setOperacionId(op.getId());reversion.setFechaEfectiva(fecha);
   reversiones.saveAndFlush(reversion);
   var detalle=new ArrayList<ReciboReversionPagoResponse.Aplicacion>();
   // Calcular primero el saldo final por guía, incluso si varias aplicaciones apuntan a ella.
   for(var a:originales) saldos.merge(a.getGuiaId(),netos.get(a.getId()),BigDecimal::add);
   for(var a:originales) {
    var neto=netos.get(a.getId());
    if(neto.signum()==0) continue;
    var c=new CompensacionAplicacion();c.setAplicacionId(a.getId());c.setOperacionId(op.getId());c.setMonto(neto);c.setFechaEfectiva(fecha);
    compensaciones.saveAndFlush(c);
    detalle.add(new ReciboReversionPagoResponse.Aplicacion(a.getId(),c.getId(),a.getGuiaId(),neto,saldos.get(a.getGuiaId())));
   }
   // Releer por el cálculo financiero común para validar el estado final antes de confirmar.
   var despues=guias.bloquearSeleccionParaCobro(clienteId,ids);
   for(var g:despues) if(g.saldoPendiente().compareTo(saldos.get(g.id()))!=0) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   credito.total(clienteId); // Revertido con neto no nulo es inconsistente y hace rollback.
   var recibo=new ReciboReversionPagoResponse(1,op.getId(),reversion.getId(),pagoId,pago.getMonto(),fecha,op.getRegistradoEn(),List.copyOf(detalle));
   var h=new HistorialCambio();h.setOperacionId(op.getId());h.setPagoId(pagoId);
   h.setAntes(json.writeValueAsString(antes));h.setDespues(json.writeValueAsString(recibo));historial.saveAndFlush(h);
   return json.writeValueAsString(recibo);
  });
 }
 private static ResponseStatusException error(HttpStatus status) {return new ResponseStatusException(status);}
}
