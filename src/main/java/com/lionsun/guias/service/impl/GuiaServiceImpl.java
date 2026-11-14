package com.lionsun.guias.service.impl;

import com.lionsun.guias.dto.*;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.repository.*;
import com.lionsun.guias.mapper.GuiaMapper;
import com.lionsun.guias.service.GuiaService;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.identidad.entity.RolUsuario;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.operaciones.service.*;
import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import java.math.RoundingMode;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR')")
public class GuiaServiceImpl implements GuiaService {
 private final VentaRepository ventas;
 private final AjusteRepository ajustes;
 private final ClienteRepository clientes;
 private final UsuarioRepository usuarios;
 private final HistorialCambioRepository historial;
 private final EjecutorOperacion ejecutor;
 private final GuiaMapper mapper;
 private final Clock clock;
 private final com.lionsun.guias.service.BarreraFaseSinPagos barrera;
 private final JsonMapper json=JsonMapper.builder().build();

 public GuiaServiceImpl(VentaRepository ventas,AjusteRepository ajustes,ClienteRepository clientes,
    UsuarioRepository usuarios,HistorialCambioRepository historial,EjecutorOperacion ejecutor,GuiaMapper mapper,Clock clock,
    com.lionsun.guias.service.BarreraFaseSinPagos barrera) {
  this.ventas=ventas; this.ajustes=ajustes; this.clientes=clientes; this.usuarios=usuarios;
  this.historial=historial; this.ejecutor=ejecutor; this.mapper=mapper; this.clock=clock;
  this.barrera=barrera;
 }

 @Override
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public GuiaResponse obtener(Integer id) {
  var venta=ventas.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  return respuestaConsulta(venta);
 }

 @Override
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public GuiaResponse buscarPorNumero(String numero) {
  if(numero==null || !numero.matches("[0-9]{6}"))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  var venta=ventas.findByNumeroGuia(numero).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  return respuestaConsulta(venta);
 }

 @Override
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public PaginaGuiasResponse listarPorCliente(Integer clienteId,int page,int size) {
  if(page<0 || size<1 || size>100)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  if(!clientes.existsById(clienteId))
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  var orden=org.springframework.data.domain.Sort.by(
    org.springframework.data.domain.Sort.Order.desc("fechaEntrega"),
    org.springframework.data.domain.Sort.Order.desc("id"));
  var pagina=ventas.findByClienteId(clienteId,org.springframework.data.domain.PageRequest.of(page,size,orden));
  if(pagina.isEmpty()) return new PaginaGuiasResponse(java.util.List.of(),page,size,false);
  var ids=pagina.getContent().stream().map(Venta::getId).toList();
  var importes=new java.util.HashMap<Integer,java.math.BigDecimal>();
  for(var inicial:ajustes.importesPorVentasYTipo(ids,TipoAjuste.INICIAL)) {
   var monto=inicial.getMonto();
   if(monto==null || monto.signum()<=0 || importes.putIfAbsent(inicial.getVentaId(),monto)!=null)
    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
  }
  var contenido=pagina.getContent().stream().map(venta->{
   var monto=importes.get(venta.getId());
   if(monto==null) throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
   return mapper.toResponse(venta,monto);
  }).toList();
  return new PaginaGuiasResponse(contenido,page,size,pagina.hasNext());
 }

 private GuiaResponse respuestaConsulta(Venta venta) {
  var importes=ajustes.importesPorVentaYTipo(venta.getId(),TipoAjuste.INICIAL);
  if(importes.size()!=1 || importes.get(0)==null || importes.get(0).signum()<=0)
   throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
  return mapper.toResponse(venta,importes.get(0));
 }

 @Override public String corregir(Integer id,String key,CorregirGuiaBasicaRequest r) {
  String motivo=r==null?null:ComandoCanonico.text(r.getMotivo());
  String observaciones=r==null?null:ComandoCanonico.text(r.getObservaciones());
  if(r==null || r.getVersion()==null || r.getVersion()<0 || motivo==null || motivo.length()>1000
     || (!r.tieneDocenas() && !r.tieneFecha() && !r.tieneObservaciones())
     || (r.tieneDocenas() && (r.getCantidadDocenas()==null || r.getCantidadDocenas()<=0))
     || (r.tieneFecha() && (r.getFechaEntrega()==null ||
        r.getFechaEntrega().isAfter(LocalDate.now(clock.withZone(ZoneId.of("America/Lima"))))))
     || (r.getObservaciones()!=null && r.getObservaciones().length()>1000))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
    .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  return ejecutor.execute(actor.getId(),"CORREGIR_GUIA_BASICA",key,
    ComandoCanonico.hash("CORREGIR_GUIA_BASICA",id,r.getVersion(),motivo,
      r.tieneDocenas(),r.getCantidadDocenas(),r.tieneFecha(),
      r.getFechaEntrega()==null?null:r.getFechaEntrega().toString(),r.tieneObservaciones(),observaciones),motivo,operacion->{
    barrera.verificar();
    var venta=ventas.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    if(actor.getRol()==RolUsuario.VENDEDOR && !actor.getId().equals(venta.getVendedor().getId()))
     throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    if(!java.util.Objects.equals(r.getVersion(),venta.getVersion()))
     throw new ResponseStatusException(HttpStatus.CONFLICT);
    var antes=respuestaConsulta(venta);
    Integer docenas=r.tieneDocenas()?r.getCantidadDocenas():venta.getCantidadDocenas();
    LocalDate fecha=r.tieneFecha()?r.getFechaEntrega():venta.getFechaEntrega();
    String texto=r.tieneObservaciones()?observaciones:venta.getObservaciones();
    if(java.util.Objects.equals(docenas,venta.getCantidadDocenas()) &&
       java.util.Objects.equals(fecha,venta.getFechaEntrega()) && java.util.Objects.equals(texto,venta.getObservaciones()))
     throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    venta.setCantidadDocenas(docenas);venta.setFechaEntrega(fecha);venta.setObservaciones(texto);
    ventas.flush();
    var despues=mapper.toResponse(venta,antes.importeInicial());
    var cambio=new HistorialCambio();
    cambio.setOperacionId(operacion.getId());cambio.setVentaId(id);
    cambio.setAntes(json.writeValueAsString(antes));cambio.setDespues(json.writeValueAsString(despues));
    historial.saveAndFlush(cambio);
    return json.writeValueAsString(new ReciboGuiaResponse(1,operacion.getId(),despues));
  });
 }

 @Override public String registrar(String key,RegistrarGuiaRequest r) {
  if(r==null || r.clienteId()==null || r.clienteId()<=0 || r.numeroGuia()==null
     || !r.numeroGuia().matches("[0-9]{6}") || r.cantidadDocenas()==null || r.cantidadDocenas()<=0
     || r.fechaEntrega()==null || r.fechaEntrega().isAfter(LocalDate.now(clock.withZone(ZoneId.of("America/Lima"))))
     || r.importeTotal()==null || r.importeTotal().signum()<=0
     || r.importeTotal().compareTo(new java.math.BigDecimal("99999999999999999.99"))>0
     || (r.observaciones()!=null && r.observaciones().length()>1000)
     || (r.vendedorId()!=null && r.vendedorId()<=0)) {
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos de guia invalidos");
  }
  java.math.BigDecimal importe;
  try { importe=r.importeTotal().setScale(2,RoundingMode.UNNECESSARY); }
  catch(ArithmeticException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Importe requiere centavos exactos");}
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
    .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  if(actor.getRol()==RolUsuario.VENDEDOR && r.vendedorId()!=null)
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo el administrador selecciona responsable");
  Integer responsable=r.vendedorId()==null?actor.getId():r.vendedorId();
  String observaciones=ComandoCanonico.text(r.observaciones());
  return ejecutor.execute(actor.getId(),"REGISTRAR_GUIA",key,
    ComandoCanonico.hash("REGISTRAR_GUIA",r.clienteId(),r.numeroGuia(),r.fechaEntrega().toString(),
      r.cantidadDocenas(),importe.toPlainString(),observaciones,responsable),null,operacion->{
    var cliente=clientes.lockById(r.clienteId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Cliente inexistente"));
    if(!Boolean.TRUE.equals(cliente.getActivo())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Cliente inactivo");
    var vendedor=usuarios.findById(responsable).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Responsable inexistente"));
    if(!Boolean.TRUE.equals(vendedor.getActivo()) || (vendedor.getRol()!=RolUsuario.VENDEDOR && !vendedor.getId().equals(actor.getId())))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Responsable no autorizado");
    var venta=new Venta();
    venta.setNumeroGuia(r.numeroGuia()); venta.setCliente(cliente); venta.setVendedor(vendedor);
    venta.setFechaEntrega(r.fechaEntrega()); venta.setCantidadDocenas(r.cantidadDocenas());
    venta.setObservaciones(observaciones); venta.setOrigen(OrigenVenta.NUEVA); venta.setOperacionAltaId(operacion.getId());
    ventas.saveAndFlush(venta);
    var inicial=new Ajuste();
    inicial.setVenta(venta); inicial.setCliente(cliente); inicial.setOperacionId(operacion.getId());
    inicial.setTipo(TipoAjuste.INICIAL); inicial.setMonto(importe); inicial.setFechaEfectiva(r.fechaEntrega()); inicial.setSecuencia(1);
    ajustes.saveAndFlush(inicial);
    var respuesta=mapper.toResponse(venta,importe);
    var cambio=new HistorialCambio();
    cambio.setOperacionId(operacion.getId()); cambio.setVentaId(venta.getId());
    cambio.setDespues(json.writeValueAsString(respuesta)); historial.saveAndFlush(cambio);
    return json.writeValueAsString(new ReciboGuiaResponse(1,operacion.getId(),respuesta));
  });
 }
}
