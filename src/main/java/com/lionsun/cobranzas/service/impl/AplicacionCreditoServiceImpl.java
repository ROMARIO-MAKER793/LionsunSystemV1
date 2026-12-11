package com.lionsun.cobranzas.service.impl;

import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.cobranzas.dto.*;
import com.lionsun.cobranzas.entity.*;
import com.lionsun.cobranzas.repository.AplicacionPagoRepository;
import com.lionsun.cobranzas.service.*;
import com.lionsun.guias.entity.Venta;
import com.lionsun.guias.service.GuiaService;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.operaciones.service.*;
import jakarta.persistence.*;
import java.math.*;
import java.time.ZoneId;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR')")
public class AplicacionCreditoServiceImpl implements AplicacionCreditoService {
 private final ClienteRepository clientes;
 private final CreditoConsultaService credito;
 private final GuiaService guias;
 private final UsuarioRepository usuarios;
 private final AplicacionPagoRepository aplicaciones;
 private final HistorialCambioRepository historial;
 private final EjecutorOperacion ejecutor;
 @PersistenceContext private EntityManager em;
 private final JsonMapper json=JsonMapper.builder().build();

 @Override public String aplicar(Integer clienteId,String clave,AplicarCreditoRequest r) {
  String motivo=r==null?null:ComandoCanonico.text(r.motivo());
  if(clienteId==null || clienteId<=0 || r==null || r.guiaId()==null || r.guiaId()<=0
    || r.monto()==null || r.monto().signum()<=0
    || r.monto().compareTo(new BigDecimal("99999999999999999.99"))>0
    || motivo==null || motivo.length()>1000) throw error(HttpStatus.BAD_REQUEST);
  BigDecimal monto;
  try {monto=r.monto().setScale(2,RoundingMode.UNNECESSARY);}
  catch(ArithmeticException e) {throw error(HttpStatus.BAD_REQUEST);}
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
    .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->error(HttpStatus.UNAUTHORIZED));
  return ejecutor.execute(actor.getId(),"APLICAR_CREDITO",clave,
    ComandoCanonico.hash("APLICAR_CREDITO",clienteId,r.guiaId(),monto.toPlainString(),motivo),motivo,op->{
   clientes.bloquearCuentaCobro(clienteId).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   var antesCredito=credito.disponibilidad(clienteId);
   var guia=guias.bloquearSeleccionParaCobro(clienteId,List.of(r.guiaId())).getFirst();
   var fecha=op.getRegistradoEn().atZone(ZoneId.of("America/Lima")).toLocalDate();
   if(guia.operacionAnulacionId()!=null || guia.fechaEntrega().isAfter(fecha) || guia.saldoPendiente().compareTo(monto)<0
     || antesCredito.total().compareTo(monto)<0) throw error(HttpStatus.CONFLICT);
   // Las fuentes completas vienen ordenadas por fechaPago e ID; no página HTTP.
   BigDecimal restante=monto;
   var detalle=new ArrayList<ReciboAplicacionCreditoResponse.Aplicacion>();
   em.lock(em.getReference(Venta.class,r.guiaId()),LockModeType.PESSIMISTIC_FORCE_INCREMENT);
   for(var fuente:antesCredito.fuentes()) {
    if(restante.signum()==0) break;
    if(fuente.fechaPago()==null || fuente.fechaPago().isAfter(fecha)) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
    if(guia.aperturaHistorica()!=null && fuente.fechaPago().isBefore(guia.aperturaHistorica().fechaCorte()))
     throw error(HttpStatus.CONFLICT);
    var importe=restante.min(fuente.disponible());
    if(importe.signum()<=0) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
    var a=new AplicacionPago();a.setPago(em.getReference(Pago.class,fuente.pagoId()));
    a.setVenta(em.getReference(Venta.class,r.guiaId()));a.setOperacionId(op.getId());
    a.setSecuencia(detalle.size()+1);a.setMontoAplicado(importe);a.setFechaAplicacion(fecha);
    aplicaciones.saveAndFlush(a);
    detalle.add(new ReciboAplicacionCreditoResponse.Aplicacion(a.getId(),fuente.pagoId(),fuente.codigoPago(),a.getSecuencia(),importe));
    restante=restante.subtract(importe);
   }
   if(restante.signum()!=0) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   var saldo=guias.bloquearSeleccionParaCobro(clienteId,List.of(r.guiaId())).getFirst().saldoPendiente();
   var disponible=credito.total(clienteId);
   if(saldo.compareTo(guia.saldoPendiente().subtract(monto))!=0
     || disponible.compareTo(antesCredito.total().subtract(monto))!=0) throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   var recibo=new ReciboAplicacionCreditoResponse(1,op.getId(),clienteId,r.guiaId(),actor.getId(),
     op.getRegistradoEn(),fecha,motivo,monto,List.copyOf(detalle),disponible,saldo);
   var h=new HistorialCambio();h.setOperacionId(op.getId());h.setClienteId(clienteId);
   h.setAntes(json.writeValueAsString(Map.of("creditoDisponible",antesCredito.total(),"saldoGuia",guia.saldoPendiente())));
   String resultado=json.writeValueAsString(recibo);h.setDespues(resultado);historial.saveAndFlush(h);
   return resultado;
  });
 }
 private static ResponseStatusException error(HttpStatus status) {return new ResponseStatusException(status);}
}
