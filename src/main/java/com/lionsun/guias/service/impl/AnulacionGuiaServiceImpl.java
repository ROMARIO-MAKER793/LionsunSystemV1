package com.lionsun.guias.service.impl;
import com.lionsun.guias.service.*;
import com.lionsun.guias.dto.*;
import com.lionsun.guias.entity.*;
import com.lionsun.guias.repository.*;
import com.lionsun.cobranzas.repository.*;
import com.lionsun.cobranzas.service.CreditoConsultaService;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.operaciones.service.*;
import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import java.math.*;
import java.time.*;
import java.util.*;
import jakarta.persistence.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class AnulacionGuiaServiceImpl implements AnulacionGuiaService {
 private final VentaRepository ventas;private final AjusteRepository ajustes;private final ClienteRepository clientes;
 private final UsuarioRepository usuarios;private final GuiaService guias;private final CreditoConsultaService credito;
 private final AplicacionPagoRepository aplicaciones;private final CompensacionAplicacionRepository compensaciones;
 private final HistorialCambioRepository historial;private final EjecutorOperacion ejecutor;
 @PersistenceContext private EntityManager em;
 private final JsonMapper json=JsonMapper.builder().build();
 @Override public String anular(Integer id,String clave,AnularGuiaRequest r) {
  String motivo=r==null?null:ComandoCanonico.text(r.motivo());
  if(id==null || id<=0 || r==null || r.version()==null || r.version()<0 || motivo==null || motivo.length()>1000)throw error(HttpStatus.BAD_REQUEST);
  var actor=usuarios.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName())
   .filter(u->Boolean.TRUE.equals(u.getActivo())).orElseThrow(()->error(HttpStatus.UNAUTHORIZED));
  return ejecutor.execute(actor.getId(),"ANULAR_GUIA",clave,ComandoCanonico.hash("ANULAR_GUIA",id,r.version(),motivo),motivo,op->{
   int clienteId=ventas.clientePorId(id).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   clientes.bloquearCuentaCobro(clienteId).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   var venta=ventas.lockById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND));
   if(!clienteIdEquals(clienteId,venta) || !r.version().equals(venta.getVersion()) || venta.getOperacionAnulacionId()!=null)throw error(HttpStatus.CONFLICT);
   var antes=guias.bloquearSeleccionParaCobro(clienteId,List.of(id)).getFirst();
   var disponible=credito.disponibilidad(clienteId);
   var fecha=op.getRegistradoEn().atZone(ZoneId.of("America/Lima")).toLocalDate();
   var filas=aplicaciones.financierasPorGuia(id).stream().sorted(Comparator.comparing(AplicacionPagoRepository.ParaCorreccion::getId)).toList();
   var netos=new LinkedHashMap<Integer,BigDecimal>();var porPago=new HashMap<Integer,BigDecimal>();BigDecimal total=new BigDecimal("0.00");
   for(var a:filas) {
    if(!Integer.valueOf(clienteId).equals(a.getClienteId()) || a.getFecha()==null || a.getFecha().isAfter(fecha))throw error(HttpStatus.INTERNAL_SERVER_ERROR);
    var monto=exacto(a.getMonto());var compensado=exacto(a.getCompensado());var neto=monto.subtract(compensado);
    if(monto.signum()<=0 || compensado.signum()<0 || neto.signum()<0 || netos.putIfAbsent(a.getId(),neto)!=null)throw error(HttpStatus.INTERNAL_SERVER_ERROR);
    total=total.add(neto);porPago.merge(a.getPagoId(),neto,BigDecimal::add);
   }
   if(total.compareTo(antes.importeVigente().subtract(antes.saldoPendiente()))!=0)throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   // La referencia ensucia Venta: flush incrementa versión una vez antes de hijos.
   // Puerta X y lockById impiden publicar este estado transitorio.
   venta.setOperacionAnulacionId(op.getId());ventas.flush();
   var ajuste=new Ajuste();ajuste.setVenta(venta);ajuste.setCliente(venta.getCliente());ajuste.setOperacionId(op.getId());
   ajuste.setTipo(TipoAjuste.ANULACION);ajuste.setMonto(antes.importeVigente());ajuste.setFechaEfectiva(fecha);ajuste.setSecuencia(1);ajustes.saveAndFlush(ajuste);
   var detalle=new ArrayList<ReciboAnulacionGuiaResponse.Compensacion>();
   for(var a:filas) {
    var neto=netos.get(a.getId());if(neto.signum()==0)continue;
    var c=new com.lionsun.cobranzas.entity.CompensacionAplicacion();c.setAplicacionId(a.getId());c.setOperacionId(op.getId());c.setMonto(neto);c.setFechaEfectiva(fecha);
    compensaciones.saveAndFlush(c);detalle.add(new ReciboAnulacionGuiaResponse.Compensacion(c.getId(),a.getId(),a.getPagoId(),neto));
   }
   ventas.flush();
   var despues=guias.bloquearSeleccionParaCobro(clienteId,List.of(id)).getFirst();
   var finalCredito=credito.disponibilidad(clienteId);
   if(despues.importeVigente().signum()!=0 || despues.saldoPendiente().signum()!=0 || finalCredito.total().compareTo(disponible.total().add(total))!=0)throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   var antesFuentes=new HashMap<Integer,BigDecimal>();disponible.fuentes().forEach(f->antesFuentes.put(f.pagoId(),f.disponible()));
   var despuesFuentes=new HashMap<Integer,BigDecimal>();finalCredito.fuentes().forEach(f->despuesFuentes.put(f.pagoId(),f.disponible()));
   for(var p:porPago.entrySet())if(despuesFuentes.getOrDefault(p.getKey(),BigDecimal.ZERO).compareTo(antesFuentes.getOrDefault(p.getKey(),BigDecimal.ZERO).add(p.getValue()))!=0)throw error(HttpStatus.INTERNAL_SERVER_ERROR);
   var recibo=new ReciboAnulacionGuiaResponse(1,op.getId(),id,clienteId,venta.getNumeroGuia(),actor.getId(),motivo,op.getRegistradoEn(),fecha,r.version(),venta.getVersion(),
    antes.importeVigente(),ajuste.getId(),ajuste.getMonto(),List.copyOf(detalle),total,despues.importeVigente(),despues.saldoPendiente());
   String resultado=json.writeValueAsString(recibo);var h=new HistorialCambio();h.setOperacionId(op.getId());h.setVentaId(id);h.setAntes(json.writeValueAsString(antes));h.setDespues(resultado);historial.saveAndFlush(h);return resultado;
  });
 }
 private static boolean clienteIdEquals(int id,Venta v){return Integer.valueOf(id).equals(v.getCliente().getId());}
 private static BigDecimal exacto(BigDecimal n){if(n==null)throw error(HttpStatus.INTERNAL_SERVER_ERROR);try{return n.setScale(2,RoundingMode.UNNECESSARY);}catch(ArithmeticException e){throw error(HttpStatus.INTERNAL_SERVER_ERROR);}}
 private static ResponseStatusException error(HttpStatus s){return new ResponseStatusException(s);}
}
