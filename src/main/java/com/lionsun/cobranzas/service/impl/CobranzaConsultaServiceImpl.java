package com.lionsun.cobranzas.service.impl;
import com.lionsun.cobranzas.dto.*;
import com.lionsun.cobranzas.repository.*;
import com.lionsun.cobranzas.service.CobranzaConsultaService;
import com.lionsun.clientes.repository.ClienteRepository;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@RequiredArgsConstructor
@Transactional(readOnly=true)
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
public class CobranzaConsultaServiceImpl implements CobranzaConsultaService {
 private final CobranzaRepository cobranzas;
 private final PagoRepository pagos;
 private final AplicacionPagoRepository aplicaciones;
 private final ClienteRepository clientes;
 private final ReversionPagoRepository reversiones;
 private final CompensacionAplicacionRepository compensaciones;
 private final com.lionsun.cobranzas.service.CreditoConsultaService credito;
 private void puerta(Integer id) {
  clientes.bloquearCuentaLectura(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
 @Override public PaginaCobranzasResponse listar(Integer clienteId,int page,int size) {
  if(page<0 || size<1 || size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  puerta(clienteId);
  var pagina=cobranzas.historial(clienteId,org.springframework.data.domain.PageRequest.of(page,size));
  return new PaginaCobranzasResponse(completar(pagina.getContent()),page,size,pagina.hasNext());
 }
 @Override public CobranzaConsultaResponse obtener(Integer id) {
  var cliente=cobranzas.clientePorId(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  puerta(cliente);
  var cabecera=cobranzas.cabecera(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  if(!cliente.equals(cabecera.getClienteId())) throw new ResponseStatusException(HttpStatus.CONFLICT);
  return completar(List.of(cabecera)).getFirst();
 }
 private List<CobranzaConsultaResponse> completar(List<CobranzaRepository.Cabecera> cabeceras) {
  if(cabeceras.isEmpty()) return List.of();
  cabeceras.stream().map(CobranzaRepository.Cabecera::getClienteId).distinct().forEach(credito::total);
  var ids=cabeceras.stream().map(CobranzaRepository.Cabecera::getId).toList();
  var filas=pagos.consultarPorCobranzas(ids);
  var porCobranza=filas.stream().collect(Collectors.groupingBy(PagoRepository.Consulta::getCobranzaId));
  if(porCobranza.size()!=ids.size() || ids.stream().anyMatch(id->!porCobranza.containsKey(id) || porCobranza.get(id).size()!=1)) inconsistencia();
  var porPago=aplicaciones.consultarPorPagos(filas.stream().map(PagoRepository.Consulta::getId).toList()).stream()
    .collect(Collectors.groupingBy(AplicacionPagoRepository.Consulta::getPagoId));
  var porReversion=reversiones.consultarPorPagos(filas.stream().map(PagoRepository.Consulta::getId).toList()).stream()
    .collect(Collectors.toMap(ReversionPagoRepository.Consulta::getPagoId,r->r));
  var porCompensacion=compensaciones.consultarPorPagos(filas.stream().map(PagoRepository.Consulta::getId).toList()).stream()
    .collect(Collectors.groupingBy(CompensacionAplicacionRepository.Consulta::getAplicacionId));
  return cabeceras.stream().map(c->{
   var p=porCobranza.get(c.getId()).getFirst();
   var originales=porPago.getOrDefault(p.getId(),List.of());
   var detalle=originales.stream().map(a->{
    var cs=porCompensacion.getOrDefault(a.getId(),List.of());
    var neto=a.getMonto().subtract(cs.stream().map(CompensacionAplicacionRepository.Consulta::getMonto).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add));
    return new AplicacionConsultaResponse(a.getId(),a.getGuiaId(),a.getNumero(),a.getMonto(),a.getFecha(),a.getOperacionId(),
      Objects.equals(a.getOperacionId(),c.getOperacionId())?"INICIAL":"POSTERIOR",a.getSecuencia(),a.getActorId(),a.getTipoOperacion(),a.getRegistradoEn(),neto,
      cs.stream().map(x->new AplicacionConsultaResponse.Compensacion(x.getId(),x.getOperacionId(),x.getActorId(),x.getFecha(),x.getRegistradoEn(),x.getMonto())).toList());
   }).toList();
   var r=porReversion.get(p.getId());
   var reversion=r==null?null:new PagoConsultaResponse.Reversion(r.getId(),r.getOperacionId(),r.getActorId(),r.getActorNombre(),r.getMotivo(),r.getFecha(),r.getRegistradoEn());
   return new CobranzaConsultaResponse(c.getId(),new CobranzaConsultaResponse.Persona(c.getClienteId(),c.getClienteNombre()),
    new CobranzaConsultaResponse.Persona(c.getResponsableId(),c.getResponsableNombre()),c.getOperacionId(),c.getRegistradoEn(),
    new PagoConsultaResponse(p.getId(),p.getCodigo(),p.getMonto(),p.getMetodo(),p.getFecha(),detalle,r==null?"VIGENTE":"REVERTIDO",reversion));
  }).toList();
 }
 private static void inconsistencia() {throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);}
}
