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
  if(r==null || r.clienteId()==null || r.clienteId()<=0 || r.guiaId()==null || r.guiaId()<=0 ||
     r.monto()==null || r.monto().signum()<=0 || r.monto().compareTo(new BigDecimal("99999999999999999.99"))>0 ||
     r.metodoPago()==null || r.fechaPago()==null || r.fechaPago().isAfter(hoy) ||
     (r.referencia()!=null && r.referencia().length()>100) || (r.observaciones()!=null && r.observaciones().length()>1000))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  BigDecimal monto;
  try {monto=r.monto().setScale(2,RoundingMode.UNNECESSARY);}
  catch(ArithmeticException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST);}
  String referencia=ComandoCanonico.text(r.referencia()), observaciones=ComandoCanonico.text(r.observaciones());
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
   .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  return ejecutor.execute(actor.getId(),"REGISTRAR_COBRANZA",key,
   ComandoCanonico.hash("REGISTRAR_COBRANZA",r.clienteId(),r.guiaId(),monto.toPlainString(),r.metodoPago().name(),
     r.fechaPago().toString(),referencia,observaciones),null,op->{
    var cliente=clientes.lockById(r.clienteId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    var venta=ventas.lockById(r.guiaId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    if(!venta.getCliente().getId().equals(cliente.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT);
    if(venta.getFechaEntrega().isAfter(hoy)) throw new ResponseStatusException(HttpStatus.CONFLICT);
    var antes=guias.obtener(venta.getId());
    if(monto.compareTo(antes.saldoPendiente())>0) throw new ResponseStatusException(HttpStatus.CONFLICT);
    // Lock exclusivo antes de insertar hijos: conserva la coherencia de los lectores F3.
    entityManager.lock(venta,LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    var cobranza=new Cobranza(); cobranza.setCliente(cliente);cobranza.setVendedor(actor);
    cobranza.setOperacionId(op.getId());cobranza.setObservaciones(observaciones);cobranzas.saveAndFlush(cobranza);
    var pago=new Pago();pago.setCobranza(cobranza);pago.setPosicion(1);pago.setCodigoUnico("PAGO-"+op.getId()+"-1");
    pago.setMonto(monto);pago.setMetodo(r.metodoPago());pago.setFechaPago(r.fechaPago());pago.setReferencia(referencia);pagos.saveAndFlush(pago);
    var aplicacion=new AplicacionPago();aplicacion.setPago(pago);aplicacion.setVenta(venta);aplicacion.setOperacionId(op.getId());
    aplicacion.setSecuencia(1);aplicacion.setMontoAplicado(monto);aplicacion.setFechaAplicacion(hoy);aplicaciones.saveAndFlush(aplicacion);
    var recibo=new ReciboCobranzaResponse(1,op.getId(),cobranza.getId(),pago.getId(),aplicacion.getId(),pago.getCodigoUnico(),
      monto,pago.getMetodo(),pago.getFechaPago(),hoy,monto,antes.saldoPendiente().subtract(monto));
    var cambio=new HistorialCambio();cambio.setOperacionId(op.getId());cambio.setPagoId(pago.getId());
    cambio.setDespues(json.writeValueAsString(recibo));historial.saveAndFlush(cambio);
    return json.writeValueAsString(recibo);
   });
 }
}