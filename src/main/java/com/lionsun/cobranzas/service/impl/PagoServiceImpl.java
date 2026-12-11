package com.lionsun.cobranzas.service.impl;
import com.lionsun.cobranzas.dto.*;
import com.lionsun.cobranzas.entity.*;
import com.lionsun.cobranzas.repository.*;
import com.lionsun.cobranzas.service.PagoService;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.guias.repository.VentaRepository;
import com.lionsun.guias.service.GuiaService;
import com.lionsun.operaciones.service.*;
import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR')")
public class PagoServiceImpl implements PagoService {
 private final CobranzaRepository cobranzas;
 private final PagoRepository pagos;
 private final AplicacionPagoRepository aplicaciones;
 private final ClienteRepository clientes;
 private final UsuarioRepository usuarios;
 private final VentaRepository ventas;
 private final GuiaService guias;
 private final HistorialCambioRepository historial;
 private final EjecutorOperacion ejecutor;
 private final Clock clock;
 @PersistenceContext private EntityManager entityManager;
 private final JsonMapper json=JsonMapper.builder().build();
 @Override public String registrar(String key,RegistrarCobranzaRequest r) {
  LocalDate hoy=LocalDate.now(clock.withZone(ZoneId.of("America/Lima")));
  if(r==null || r.clienteId()==null || r.clienteId()<=0 || ((r.esFifo() || r.esManual())?r.guiaId()!=null:(r.guiaId()==null || r.guiaId()<=0)) ||
     r.monto()==null || r.monto().signum()<=0 || r.monto().compareTo(new BigDecimal("99999999999999999.99"))>0 ||
     r.metodoPago()==null || r.fechaPago()==null || r.fechaPago().isAfter(hoy) ||
     (r.referencia()!=null && r.referencia().length()>100) || (r.observaciones()!=null && r.observaciones().length()>1000))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  BigDecimal monto;
  try {monto=r.monto().setScale(2,RoundingMode.UNNECESSARY);}
  catch(ArithmeticException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST);}
  var seleccion=normalizarManual(r,monto);
  String referencia=ComandoCanonico.text(r.referencia()), observaciones=ComandoCanonico.text(r.observaciones());
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
   .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  byte[] huella=r.esManual()
   ?ComandoCanonico.hash("REGISTRAR_COBRANZA","MANUAL",r.clienteId(),monto.toPlainString(),r.metodoPago().name(),r.fechaPago().toString(),referencia,observaciones,
       seleccion.stream().map(a->java.util.List.of(a.guiaId(),a.monto().toPlainString())).toList())
   :r.esFifo()
   ?ComandoCanonico.hash("REGISTRAR_COBRANZA","FIFO",r.clienteId(),monto.toPlainString(),r.metodoPago().name(),r.fechaPago().toString(),referencia,observaciones)
   :ComandoCanonico.hash("REGISTRAR_COBRANZA",r.clienteId(),r.guiaId(),monto.toPlainString(),r.metodoPago().name(),r.fechaPago().toString(),referencia,observaciones);
  return ejecutor.execute(actor.getId(),"REGISTRAR_COBRANZA",key,
   huella,null,op->{
    var cliente=clientes.bloquearCuentaCobro(r.clienteId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    if(r.esManual()) return registrarManual(r,seleccion,monto,hoy,referencia,observaciones,actor,cliente,op);
    if(r.esFifo()) return registrarFifo(r,monto,hoy,referencia,observaciones,actor,cliente,op);
    var titular=ventas.clientePorId(r.guiaId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    if(!titular.equals(cliente.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT);
    // Bloquear por ID antes de distribuir: la prioridad GUIA no determina el orden de locks.
    var bloqueadas=guias.bloquearParaCobro(cliente.getId());
    var antes=bloqueadas.stream().filter(g->g.id().equals(r.guiaId())).findFirst()
      .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT));
    if(antes.operacionAnulacionId()!=null || antes.fechaEntrega().isAfter(hoy)) throw new ResponseStatusException(HttpStatus.CONFLICT);
    if(monto.compareTo(antes.saldoPendiente())>0)
     return registrarAutomatico(r,bloqueadas,monto,hoy,referencia,observaciones,actor,cliente,op);
    validarCorte(antes,r.fechaPago());
    var venta=entityManager.getReference(com.lionsun.guias.entity.Venta.class,r.guiaId());
    // Lock exclusivo antes de insertar hijos: conserva la coherencia de los lectores F3.
    entityManager.lock(venta,LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    var pago=crearPago(r,monto,referencia,observaciones,actor,cliente,op);
    var aplicacion=new AplicacionPago();aplicacion.setPago(pago);aplicacion.setVenta(venta);aplicacion.setOperacionId(op.getId());
    aplicacion.setSecuencia(1);aplicacion.setMontoAplicado(monto);aplicacion.setFechaAplicacion(hoy);aplicaciones.saveAndFlush(aplicacion);
    var recibo=new ReciboCobranzaResponse(1,op.getId(),pago.getCobranza().getId(),pago.getId(),aplicacion.getId(),pago.getCodigoUnico(),
      monto,pago.getMetodo(),pago.getFechaPago(),hoy,monto,antes.saldoPendiente().subtract(monto));
    var cambio=new HistorialCambio();cambio.setOperacionId(op.getId());cambio.setPagoId(pago.getId());
    cambio.setDespues(json.writeValueAsString(recibo));historial.saveAndFlush(cambio);
    return json.writeValueAsString(recibo);
   });
 }
 private record Distribucion(com.lionsun.guias.dto.GuiaResponse guia,BigDecimal monto) {}
 private static void validarCorte(com.lionsun.guias.dto.GuiaResponse guia,LocalDate fechaPago) {
  if(guia.aperturaHistorica()!=null && fechaPago.isBefore(guia.aperturaHistorica().fechaCorte()))
   throw new ResponseStatusException(HttpStatus.CONFLICT,"El pago precede al corte de la guia historica");
 }
 private String registrarFifo(RegistrarCobranzaRequest r,BigDecimal monto,LocalDate hoy,String referencia,String observaciones,
     com.lionsun.identidad.entity.Usuario actor,com.lionsun.clientes.entity.Cliente cliente,com.lionsun.operaciones.entity.Operacion op) {
  return registrarAutomatico(r,guias.bloquearParaCobro(cliente.getId()),monto,hoy,referencia,observaciones,actor,cliente,op);
 }
 private String registrarAutomatico(RegistrarCobranzaRequest r,java.util.List<com.lionsun.guias.dto.GuiaResponse> bloqueadas,
     BigDecimal monto,LocalDate hoy,String referencia,String observaciones,
     com.lionsun.identidad.entity.Usuario actor,com.lionsun.clientes.entity.Cliente cliente,com.lionsun.operaciones.entity.Operacion op) {
  var pendientes=bloqueadas.stream()
    .filter(g->g.operacionAnulacionId()==null && g.saldoPendiente().signum()>0)
    .sorted(java.util.Comparator.comparing((com.lionsun.guias.dto.GuiaResponse g)->!r.esFifo() && g.id().equals(r.guiaId()) ? 0 : 1)
      .thenComparing(com.lionsun.guias.dto.GuiaResponse::fechaEntrega)
      .thenComparing(com.lionsun.guias.dto.GuiaResponse::id)).toList();
  var distribucion=new java.util.ArrayList<Distribucion>();
  BigDecimal restante=monto;
  for(var guia:pendientes) {
   if(restante.signum()==0) break;
   if(guia.fechaEntrega().isAfter(hoy)) throw new ResponseStatusException(HttpStatus.CONFLICT);
   BigDecimal aplicado=restante.min(guia.saldoPendiente());
   distribucion.add(new Distribucion(guia,aplicado));restante=restante.subtract(aplicado);
  }
  // Estado y saldos vigentes están protegidos por la puerta X. Si no se
  // cancela deuda, ingresar crédito a un inactivo exige al administrador autenticado.
  if(!Boolean.TRUE.equals(cliente.getActivo()) && distribucion.isEmpty()
    && SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
      .noneMatch(a->a.getAuthority().equals("ROLE_ADMINISTRADOR")))
   throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  return registrarDistribucion(r,distribucion,r.esFifo() && restante.signum()==0 ? 2 : 4,
    monto,hoy,referencia,observaciones,actor,cliente,op);
 }
 private String registrarDistribucion(RegistrarCobranzaRequest r,java.util.List<Distribucion> distribucion,int versionContrato,
     BigDecimal monto,LocalDate hoy,String referencia,String observaciones,
     com.lionsun.identidad.entity.Usuario actor,com.lionsun.clientes.entity.Cliente cliente,com.lionsun.operaciones.entity.Operacion op) {
  BigDecimal total=distribucion.stream().map(Distribucion::monto).reduce(new BigDecimal("0.00"),BigDecimal::add);
  BigDecimal creditoGenerado=monto.subtract(total);
  if(creditoGenerado.signum()<0 || distribucion.stream().anyMatch(d->d.monto().signum()<=0 || d.monto().compareTo(d.guia().saldoPendiente())>0))
   throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
  distribucion.forEach(d->validarCorte(d.guia(),r.fechaPago()));
  // Adquirir TODOS los locks exclusivos antes de insertar hijos. Los lectores
  // pueden terminar sus sumas mientras el escritor espera, como en F3/F4.1.
  distribucion.stream().map(d->d.guia().id()).sorted().forEach(id->
    entityManager.lock(entityManager.getReference(com.lionsun.guias.entity.Venta.class,id),LockModeType.PESSIMISTIC_FORCE_INCREMENT));
  var pago=crearPago(r,monto,referencia,observaciones,actor,cliente,op);
  var detalle=new java.util.ArrayList<ReciboCobranzaDistribuidaResponse.Aplicacion>();
  for(var destino:distribucion) {
   var aplicacion=new AplicacionPago();aplicacion.setPago(pago);
   aplicacion.setVenta(entityManager.getReference(com.lionsun.guias.entity.Venta.class,destino.guia().id()));
   aplicacion.setOperacionId(op.getId());aplicacion.setSecuencia(detalle.size()+1);
   aplicacion.setMontoAplicado(destino.monto());aplicacion.setFechaAplicacion(hoy);aplicaciones.saveAndFlush(aplicacion);
   detalle.add(new ReciboCobranzaDistribuidaResponse.Aplicacion(aplicacion.getId(),destino.guia().id(),destino.monto(),destino.guia().saldoPendiente().subtract(destino.monto())));
  }
  Object recibo=versionContrato==4
    ?new ReciboCobranzaCreditoResponse(4,op.getId(),pago.getCobranza().getId(),pago.getId(),pago.getCodigoUnico(),
      monto,pago.getMetodo(),pago.getFechaPago(),hoy,r.esFifo()?ModoDistribucion.FIFO:ModoDistribucion.GUIA,
      java.util.List.copyOf(detalle),total,creditoGenerado,actor.getId(),op.getRegistradoEn())
    :new ReciboCobranzaDistribuidaResponse(versionContrato,op.getId(),pago.getCobranza().getId(),pago.getId(),pago.getCodigoUnico(),
      monto,pago.getMetodo(),pago.getFechaPago(),hoy,java.util.List.copyOf(detalle));
  var cambio=new HistorialCambio();cambio.setOperacionId(op.getId());cambio.setPagoId(pago.getId());
  cambio.setDespues(json.writeValueAsString(recibo));historial.saveAndFlush(cambio);
  return json.writeValueAsString(recibo);
 }
 private Pago crearPago(RegistrarCobranzaRequest r,BigDecimal monto,String referencia,String observaciones,
     com.lionsun.identidad.entity.Usuario actor,com.lionsun.clientes.entity.Cliente cliente,com.lionsun.operaciones.entity.Operacion op) {
  var cobranza=new Cobranza();cobranza.setCliente(cliente);cobranza.setVendedor(actor);
  cobranza.setOperacionId(op.getId());cobranza.setObservaciones(observaciones);cobranzas.saveAndFlush(cobranza);
  var pago=new Pago();pago.setCobranza(cobranza);pago.setPosicion(1);pago.setCodigoUnico("PAGO-"+op.getId()+"-1");
  pago.setMonto(monto);pago.setMetodo(r.metodoPago());pago.setFechaPago(r.fechaPago());pago.setReferencia(referencia);
  return pagos.saveAndFlush(pago);
 } // Canonicaliza una copia por ID, independiente del orden y escala del JSON.
 static java.util.List<AplicacionManualRequest> normalizarManual(RegistrarCobranzaRequest r,BigDecimal monto) {
  if(!r.esManual()) {
   if(r.aplicaciones()!=null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
   return java.util.List.of();
  }
  if(r.aplicaciones()==null || r.aplicaciones().isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  var porGuia=new java.util.TreeMap<Integer,BigDecimal>();
  BigDecimal total=BigDecimal.ZERO;
  for(var aplicacion:r.aplicaciones()) {
   if(aplicacion==null || aplicacion.guiaId()==null || aplicacion.guiaId()<=0 || aplicacion.monto()==null ||
      aplicacion.monto().signum()<=0 || aplicacion.monto().compareTo(new BigDecimal("99999999999999999.99"))>0)
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
   BigDecimal importe;
   try {importe=aplicacion.monto().setScale(2,RoundingMode.UNNECESSARY);}
   catch(ArithmeticException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST);}
   if(porGuia.putIfAbsent(aplicacion.guiaId(),importe)!=null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
   total=total.add(importe);
  }
  if(total.compareTo(monto)!=0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  return porGuia.entrySet().stream().map(e->new AplicacionManualRequest(e.getKey(),e.getValue())).toList();
 }
 private String registrarManual(RegistrarCobranzaRequest r,java.util.List<AplicacionManualRequest> seleccion,
     BigDecimal monto,LocalDate hoy,String referencia,String observaciones,
     com.lionsun.identidad.entity.Usuario actor,com.lionsun.clientes.entity.Cliente cliente,com.lionsun.operaciones.entity.Operacion op) {
  var bloqueadas=guias.bloquearSeleccionParaCobro(cliente.getId(),seleccion.stream().map(AplicacionManualRequest::guiaId).toList());
  var porId=bloqueadas.stream().collect(java.util.stream.Collectors.toMap(com.lionsun.guias.dto.GuiaResponse::id,g->g));
  var distribucion=new java.util.ArrayList<Distribucion>();
  for(var elegida:seleccion) {
   var guia=porId.get(elegida.guiaId());
   if(guia==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
   if(guia.operacionAnulacionId()!=null || guia.fechaEntrega().isAfter(hoy) || elegida.monto().compareTo(guia.saldoPendiente())>0)
    throw new ResponseStatusException(HttpStatus.CONFLICT);
   distribucion.add(new Distribucion(guia,elegida.monto()));
  }
  return registrarDistribucion(r,distribucion,3,monto,hoy,referencia,observaciones,actor,cliente,op);
 }}
