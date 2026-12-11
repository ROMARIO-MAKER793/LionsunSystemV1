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
import java.math.BigDecimal;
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
 private final com.lionsun.cobranzas.repository.AplicacionPagoRepository aplicaciones;
 private final com.lionsun.cobranzas.repository.CompensacionAplicacionRepository compensaciones;
 private final com.lionsun.cobranzas.service.CreditoConsultaService credito;
 private final JsonMapper json=JsonMapper.builder().build();
 @jakarta.persistence.PersistenceContext
 private jakarta.persistence.EntityManager entityManager;

 public GuiaServiceImpl(VentaRepository ventas,AjusteRepository ajustes,ClienteRepository clientes,
    UsuarioRepository usuarios,HistorialCambioRepository historial,EjecutorOperacion ejecutor,GuiaMapper mapper,Clock clock,
    com.lionsun.cobranzas.repository.AplicacionPagoRepository aplicaciones,
    com.lionsun.cobranzas.repository.CompensacionAplicacionRepository compensaciones,
    com.lionsun.cobranzas.service.CreditoConsultaService credito) {
  this.ventas=ventas; this.ajustes=ajustes; this.clientes=clientes; this.usuarios=usuarios;
  this.historial=historial; this.ejecutor=ejecutor; this.mapper=mapper; this.clock=clock;
  this.aplicaciones=aplicaciones;
  this.compensaciones=compensaciones;this.credito=credito;
 }

 @Override
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 @PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
 public GuiaResponse obtener(Integer id) {
  Integer clienteId=clienteDeGuia(id);
  bloquearCuentaLectura(clienteId);
  var venta=ventas.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  verificarCliente(venta,clienteId);
  return respuestaConsulta(venta);
 }

 @Override
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 @PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
 public GuiaResponse buscarPorNumero(String numero) {
  if(numero==null || !numero.matches("[0-9]{6}"))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  Integer clienteId=ventas.clientePorNumero(numero).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  bloquearCuentaLectura(clienteId);
  var venta=ventas.findByNumeroGuia(numero).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  verificarCliente(venta,clienteId);
  return respuestaConsulta(venta);
 }

 @Override
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 @PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
 public PaginaGuiasResponse listarPorCliente(Integer clienteId,int page,int size) {
  if(page<0 || size<1 || size>100)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  bloquearCuentaLectura(clienteId);
  var orden=org.springframework.data.domain.Sort.by(
    org.springframework.data.domain.Sort.Order.desc("fechaEntrega"),
    org.springframework.data.domain.Sort.Order.desc("id"));
  var pagina=ventas.findByClienteId(clienteId,org.springframework.data.domain.PageRequest.of(page,size,orden));
  if(pagina.isEmpty()) return new PaginaGuiasResponse(java.util.List.of(),page,size,false);
  var ids=pagina.getContent().stream().map(Venta::getId).toList();
  var importes=importesPorGuias(ids);
  var pendientes=pendientesPorGuias(ids,importes);
  var contenido=pagina.getContent().stream().map(venta->{
   var monto=importes.get(venta.getId());
   return mapear(venta,monto,pendientes.get(venta.getId()));
  }).toList();
  return new PaginaGuiasResponse(contenido,page,size,pagina.hasNext());
 }

 // Requiere el lock del cliente tomado por el comando de cobranza. Todas las guias
 // se bloquean por ID antes de leer fechas/saldos: F3 puede cambiar la fecha FIFO.
 @Override
 @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
 public java.util.List<GuiaResponse> bloquearParaCobro(Integer clienteId) {
  return bloquearGuiasParaCobro(clienteId,ventas.idsPorCliente(clienteId),HttpStatus.CONFLICT);
 }
 @Override
 @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
 public java.util.List<GuiaResponse> bloquearSeleccionParaCobro(Integer clienteId,java.util.List<Integer> ids) {
  return bloquearGuiasParaCobro(clienteId,ids.stream().distinct().sorted().toList(),HttpStatus.NOT_FOUND);
 }
 private java.util.List<GuiaResponse> bloquearGuiasParaCobro(Integer clienteId,java.util.List<Integer> idsOrdenados,HttpStatus inexistente) {
  var bloqueadas=new java.util.ArrayList<Venta>();
  for(Integer id:idsOrdenados) {
   var venta=ventas.lockById(id).orElseThrow(()->new ResponseStatusException(inexistente));
   if(!venta.getCliente().getId().equals(clienteId)) throw new ResponseStatusException(HttpStatus.CONFLICT);
   bloqueadas.add(venta);
  }
  var resultado=new java.util.ArrayList<GuiaResponse>();
  // Lotes limitados evitan superar los parametros SQL Server; no una suma por guia.
  for(int inicio=0;inicio<bloqueadas.size();inicio+=500) {
   var lote=bloqueadas.subList(inicio,Math.min(inicio+500,bloqueadas.size()));
   var ids=lote.stream().map(Venta::getId).toList();
   var importes=importesPorGuias(ids);
   var pendientes=pendientesPorGuias(ids,importes);
   for(var venta:lote) {
    var importe=importes.get(venta.getId());
    resultado.add(mapear(venta,importe,pendientes.get(venta.getId())));
   }
  }
  return resultado;
 }
 private Integer clienteDeGuia(Integer id) {
  return ventas.clientePorId(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
 private void bloquearCuentaLectura(Integer clienteId) {
  clientes.bloquearCuentaLectura(clienteId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
 private static void verificarCliente(Venta venta,Integer clienteId) {
  if(!venta.getCliente().getId().equals(clienteId)) throw new ResponseStatusException(HttpStatus.CONFLICT);
 }
 private static final java.math.BigDecimal MAXIMO = new java.math.BigDecimal("99999999999999999.99");
 private record Base(TipoAjuste tipo,BigDecimal monto) {}
 private record Importes(Base base,BigDecimal vigente,AjusteRepository.Cierre cierre) {}

 // Las guias permanecen bloqueadas durante la consulta de movimientos y el mapeo.
 private java.util.Map<Integer,Importes> importesPorGuias(java.util.List<Integer> ids) {
  var iniciales=new java.util.HashMap<Integer,Base>();
  var vigentes=new java.util.HashMap<Integer,java.math.BigDecimal>();
  for(var movimiento:ajustes.movimientosPorVentas(ids)) {
   var monto=movimiento.getMonto();
   var tipo=movimiento.getTipo();
   if(!ids.contains(movimiento.getVentaId()) || tipo==null || monto==null || monto.signum()<=0 ||
       monto.compareTo(MAXIMO)>0 || monto.stripTrailingZeros().scale()>2)
    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
   if((tipo==TipoAjuste.INICIAL || tipo==TipoAjuste.APERTURA_HISTORICA)
       && iniciales.putIfAbsent(movimiento.getVentaId(),new Base(tipo,monto))!=null)
    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
   var firmado=switch(tipo) {
    case INICIAL,APERTURA_HISTORICA,CORRECCION_CARGO -> monto;
    case CORRECCION_ABONO,ANULACION -> monto.negate();
   };
   vigentes.merge(movimiento.getVentaId(),firmado,java.math.BigDecimal::add);
  }
  var resultado=new java.util.HashMap<Integer,Importes>();
  var cierres=new java.util.HashMap<Integer,AjusteRepository.Cierre>();
  for(var c:ajustes.cierresPorGuias(ids))if(cierres.putIfAbsent(c.getGuiaId(),c)!=null)
   throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
  for(Integer id:ids) {
   var vigente=vigentes.get(id);
   if(!iniciales.containsKey(id) || vigente==null || vigente.signum()<0 || vigente.compareTo(MAXIMO)>0)
    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
   resultado.put(id,new Importes(iniciales.get(id),vigente,cierres.get(id)));
  }
  return resultado;
 }

 private java.util.Map<Integer,java.math.BigDecimal> pendientesPorGuias(java.util.List<Integer> ids,java.util.Map<Integer,Importes> importes) {
  var pendientes=new java.util.HashMap<Integer,java.math.BigDecimal>();
  importes.forEach((id,m)->pendientes.put(id,m.vigente()));
  for(var total:aplicaciones.totalesPorVentas(ids)) {
   var monto=total.getMonto();
   if(!pendientes.containsKey(total.getVentaId()) || monto==null || monto.signum()<0 || monto.stripTrailingZeros().scale()>2)
    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
   pendientes.compute(total.getVentaId(),(id,saldo)->saldo.subtract(monto));
  }
  if(pendientes.values().stream().anyMatch(s->s.signum()<0)) throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
  return pendientes;
 }
 private GuiaResponse respuestaConsulta(Venta venta) {
  var importes=importesPorGuias(java.util.List.of(venta.getId())).get(venta.getId());
  return mapear(venta,importes,pendientesPorGuias(java.util.List.of(venta.getId()),java.util.Map.of(venta.getId(),importes)).get(venta.getId()));
 }
 private GuiaResponse mapear(Venta venta,Importes importe,java.math.BigDecimal saldo) {
  ValidacionCierreGuia.validar(venta.getOperacionAnulacionId(),importe.vigente(),importe.vigente().subtract(saldo),importe.cierre());
  var base=venta.getOrigen()==OrigenVenta.HISTORICA?TipoAjuste.APERTURA_HISTORICA:TipoAjuste.INICIAL;
  if(importe.base().tipo()!=base) throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
  var r=mapper.toResponse(venta,importe.base().monto(),importe.vigente(),saldo);
  return venta.getOperacionAnulacionId()==null?r:r.anulada(venta.getOperacionAnulacionId(),importe.cierre().getFecha());
 }

 @Override public String corregirImporte(Integer id,String key,CorregirImporteGuiaRequest r) {
  String motivo=r==null?null:ComandoCanonico.text(r.motivo());
  if(r==null || r.version()==null || r.version()<0 || motivo==null || motivo.length()>1000 ||
      r.nuevoImporte()==null || r.nuevoImporte().signum()<=0 || r.nuevoImporte().compareTo(MAXIMO)>0)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  java.math.BigDecimal nuevo;
  try {nuevo=r.nuevoImporte().setScale(2,RoundingMode.UNNECESSARY);}
  catch(ArithmeticException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST);}
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
    .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  return ejecutor.execute(actor.getId(),"CORREGIR_IMPORTE_GUIA",key,
    ComandoCanonico.hash("CORREGIR_IMPORTE_GUIA",id,r.version(),motivo,nuevo.toPlainString()),motivo,operacion->{

    Integer clienteId=clienteDeGuia(id);
    clientes.bloquearCuentaCobro(clienteId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    var venta=ventas.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    verificarCliente(venta,clienteId);
    if(venta.getOperacionAnulacionId()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT);
    if(actor.getRol()==RolUsuario.VENDEDOR && (venta.getOrigen()==OrigenVenta.HISTORICA ||
        !actor.getId().equals(venta.getVendedor().getId())))
     throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    if(!java.util.Objects.equals(r.version(),venta.getVersion()))
     throw new ResponseStatusException(HttpStatus.CONFLICT);
    boolean antecedente=aplicaciones.existsByVentaId(id);
    if(antecedente && actor.getRol()==RolUsuario.VENDEDOR) throw new ResponseStatusException(HttpStatus.CONFLICT);
    var antes=respuestaConsulta(venta);
    var aplicado=antes.importeVigente().subtract(antes.saldoPendiente());
    var fecha=operacion.getRegistradoEn().atZone(ZoneId.of("America/Lima")).toLocalDate();
    var disponibleAntes=antecedente?credito.total(clienteId):java.math.BigDecimal.ZERO;
    var filas=antecedente?aplicaciones.financierasPorGuia(id):java.util.List.<com.lionsun.cobranzas.repository.AplicacionPagoRepository.ParaCorreccion>of();
    var orden=new java.util.ArrayList<PlanCompensacionGuia.Aplicacion>();
    var instantes=new java.util.HashMap<Integer,Instant>();
    for(var a:filas) {
     if(!clienteId.equals(a.getClienteId()) || a.getFecha()==null || a.getFecha().isAfter(fecha))
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
     var instante=instantes.computeIfAbsent(a.getOperacionId(),opId->LocalDateTime.parse(aplicaciones.instanteOriginal(opId)).toInstant(ZoneOffset.UTC));
     orden.add(new PlanCompensacionGuia.Aplicacion(a.getId(),a.getPagoId(),a.getOperacionId(),a.getSecuencia(),instante,a.getMonto(),a.getCompensado()));
    }
    var plan=PlanCompensacionGuia.calcular(orden,aplicado,nuevo);
    var diferencia=nuevo.subtract(antes.importeVigente());
    if(diferencia.signum()==0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    // Obtener el lock exclusivo de la fila antes de insertar movimientos hijos:
    // un lector con lock compartido puede terminar de leer sin esperar al hijo.
    entityManager.lock(venta,jakarta.persistence.LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    var ajuste=new Ajuste();
    ajuste.setVenta(venta);ajuste.setCliente(venta.getCliente());ajuste.setOperacionId(operacion.getId());
    ajuste.setTipo(diferencia.signum()>0?TipoAjuste.CORRECCION_CARGO:TipoAjuste.CORRECCION_ABONO);
    ajuste.setMonto(diferencia.abs());ajuste.setSecuencia(1);
    ajuste.setFechaEfectiva(fecha);
    ajustes.saveAndFlush(ajuste);
    var detalle=new java.util.ArrayList<ReciboCorreccionImporteResponse.Compensacion>();
    for(var liberacion:plan) {
     var c=new com.lionsun.cobranzas.entity.CompensacionAplicacion();
     c.setAplicacionId(liberacion.aplicacionId());c.setOperacionId(operacion.getId());
     c.setMonto(liberacion.monto());c.setFechaEfectiva(fecha);compensaciones.saveAndFlush(c);
     detalle.add(new ReciboCorreccionImporteResponse.Compensacion(c.getId(),liberacion.aplicacionId(),liberacion.pagoId(),liberacion.monto()));
    }
    ventas.flush();
    var despues=respuestaConsulta(venta);
    var liberado=detalle.stream().map(ReciboCorreccionImporteResponse.Compensacion::monto).reduce(new java.math.BigDecimal("0.00"),java.math.BigDecimal::add);
    if(despues.importeVigente().compareTo(nuevo)!=0 || despues.saldoPendiente().compareTo(nuevo.subtract(aplicado.subtract(liberado)))!=0
      || (antecedente && credito.total(clienteId).compareTo(disponibleAntes.add(liberado))!=0))
     throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
    var recibo=antecedente?json.writeValueAsString(new ReciboCorreccionImporteResponse(2,operacion.getId(),despues,clienteId,actor.getId(),motivo,
     antes.importeVigente(),nuevo,diferencia,ajuste.getId(),aplicado,aplicado.subtract(liberado),despues.saldoPendiente(),java.util.List.copyOf(detalle),liberado,fecha,operacion.getRegistradoEn(),venta.getVersion()))
     :json.writeValueAsString(new ReciboGuiaResponse(1,operacion.getId(),despues));
    var cambio=new HistorialCambio();
    cambio.setOperacionId(operacion.getId());cambio.setVentaId(id);
    cambio.setAntes(json.writeValueAsString(antes));cambio.setDespues(antecedente?recibo:json.writeValueAsString(despues));
    historial.saveAndFlush(cambio);
    return recibo;
  });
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

    Integer clienteId=clienteDeGuia(id);
    bloquearCuentaLectura(clienteId);
    var venta=ventas.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    verificarCliente(venta,clienteId);
    if(venta.getOperacionAnulacionId()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT);
    if(actor.getRol()==RolUsuario.VENDEDOR && (venta.getOrigen()==OrigenVenta.HISTORICA ||
        !actor.getId().equals(venta.getVendedor().getId())))
     throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    if(!java.util.Objects.equals(r.getVersion(),venta.getVersion()))
     throw new ResponseStatusException(HttpStatus.CONFLICT);
    if(aplicaciones.existsByVentaId(id)) throw new ResponseStatusException(HttpStatus.CONFLICT);
    var antes=respuestaConsulta(venta);
    Integer docenas=r.tieneDocenas()?r.getCantidadDocenas():venta.getCantidadDocenas();
    LocalDate fecha=r.tieneFecha()?r.getFechaEntrega():venta.getFechaEntrega();
    if(venta.getOrigen()==OrigenVenta.HISTORICA && !fecha.isBefore(venta.getFechaCorte()))
     throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"La entrega historica debe preceder al corte");
    String texto=r.tieneObservaciones()?observaciones:venta.getObservaciones();
    if(java.util.Objects.equals(docenas,venta.getCantidadDocenas()) &&
       java.util.Objects.equals(fecha,venta.getFechaEntrega()) && java.util.Objects.equals(texto,venta.getObservaciones()))
     throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    venta.setCantidadDocenas(docenas);venta.setFechaEntrega(fecha);venta.setObservaciones(texto);
    ventas.flush();
    var despues=mapper.toResponse(venta,antes.saldoInicial(),antes.importeVigente());
    var cambio=new HistorialCambio();
    cambio.setOperacionId(operacion.getId());cambio.setVentaId(id);
    cambio.setAntes(json.writeValueAsString(antes));cambio.setDespues(json.writeValueAsString(despues));
    historial.saveAndFlush(cambio);
    return json.writeValueAsString(new ReciboGuiaResponse(1,operacion.getId(),despues));
  });
 }

 @Override
 @PreAuthorize("hasRole('ADMINISTRADOR')")
 public LoteApertura loteApertura() {
  return ventas.loteApertura().map(l->new LoteApertura(l.getId(),l.getFechaCorte(),l.getEstado()))
      .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Lote de apertura sin configurar"));
 }

 private record EvidenciaApertura(GuiaResponse guia,Integer loteId,String fuente,String referencia,
                                  String referenciaConciliacion,Instant registradoEn) {}

 @Override
 @PreAuthorize("hasRole('ADMINISTRADOR')")
 public String registrarApertura(String key,RegistrarAperturaHistoricaRequest r) {
  var saldo=centavosApertura(r.saldoApertura());
  var original=centavosApertura(r.importeOriginal());
  var pago=centavosApertura(r.pagoPrevio());
  var referencia=ComandoCanonico.text(r.referencia());
  var motivo=ComandoCanonico.text(r.motivo());
  var conciliacion=ComandoCanonico.text(r.referenciaConciliacion());
  var observaciones=ComandoCanonico.text(r.observaciones());
  if(referencia==null || motivo==null || (original!=null && saldo.compareTo(original)>0)
      || (original!=null && pago!=null && saldo.add(pago).compareTo(original)!=0 && conciliacion==null))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Importes o referencias de apertura discordantes");
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
      .filter(u->Boolean.TRUE.equals(u.getActivo()))
      .orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  if(actor.getRol()!=RolUsuario.ADMINISTRADOR) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  String tipo="REGISTRAR_APERTURA_HISTORICA";
  var huella=ComandoCanonico.hash(tipo,r.loteId(),r.clienteId(),r.numeroGuia(),r.fechaEntrega().toString(),
      r.cantidadDocenas(),r.vendedorId(),referencia,motivo,observaciones,original==null?null:original.toPlainString(),
      pago==null?null:pago.toPlainString(),saldo.toPlainString(),conciliacion);
  return ejecutor.execute(actor.getId(),tipo,key,huella,motivo,operacion->{
   var lote=ventas.loteApertura().filter(l->l.getId().equals(r.loteId()) && "EN_CARGA".equals(l.getEstado()))
       .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Lote no disponible"));
   LocalDate corte=lote.getFechaCorte();
   if(!r.fechaEntrega().isBefore(corte) || corte.isAfter(LocalDate.now(clock.withZone(ZoneId.of("America/Lima")))))
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Fecha de entrega o corte invalida");
   var cliente=clientes.lockById(r.clienteId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
   var vendedor=r.vendedorId()==null?null:usuarios.findById(r.vendedorId())
       .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Vendedor historico inexistente"));
   var venta=new Venta();
   venta.setNumeroGuia(r.numeroGuia()); venta.setCliente(cliente); venta.setVendedor(vendedor);
   venta.setFechaEntrega(r.fechaEntrega()); venta.setCantidadDocenas(r.cantidadDocenas());
   venta.setObservaciones(observaciones); venta.setOrigen(OrigenVenta.HISTORICA); venta.setOperacionAltaId(operacion.getId());
   venta.setLoteAperturaId(lote.getId()); venta.setFechaCorte(corte); venta.setReferenciaApertura(referencia);
   venta.setImporteOriginalDocumentado(original); venta.setPagoPrevioDocumentado(pago);
   ventas.saveAndFlush(venta);
   var apertura=new Ajuste();
   apertura.setVenta(venta); apertura.setCliente(cliente); apertura.setOperacionId(operacion.getId());
   apertura.setTipo(TipoAjuste.APERTURA_HISTORICA); apertura.setMonto(saldo); apertura.setFechaEfectiva(corte);
   apertura.setSecuencia(1);
   ajustes.saveAndFlush(apertura);
   var respuesta=mapper.toResponse(venta,saldo);
   var cambio=new HistorialCambio();
   cambio.setOperacionId(operacion.getId()); cambio.setVentaId(venta.getId());
   cambio.setDespues(json.writeValueAsString(new EvidenciaApertura(respuesta,lote.getId(),lote.getFuente(),
       referencia,conciliacion,operacion.getRegistradoEn())));
   historial.saveAndFlush(cambio);
   return json.writeValueAsString(new ReciboGuiaResponse(1,operacion.getId(),respuesta));
  });
 }

 private static BigDecimal centavosApertura(BigDecimal importe) {
  return importe==null?null:importe.setScale(2,RoundingMode.UNNECESSARY);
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
