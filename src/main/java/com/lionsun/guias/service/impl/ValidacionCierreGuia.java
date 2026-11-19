package com.lionsun.guias.service.impl;
import java.math.BigDecimal;
import com.lionsun.guias.repository.AjusteRepository.Cierre;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
/** Verifica que cero sea cierre real, sin relajar la obligación de guías activas. */
public final class ValidacionCierreGuia {
 private ValidacionCierreGuia() {}
 public static void validar(Integer referencia,BigDecimal vigente,BigDecimal aplicado,Cierre cierre) {
  boolean valido=referencia==null ? vigente.signum()>0 && cierre==null
   : vigente.signum()==0 && aplicado.signum()==0 && cierre!=null
    && referencia.equals(cierre.getOperacionId()) && referencia.equals(cierre.getReferenciaId())
    && "ANULAR_GUIA".equals(cierre.getTipoOperacion()) && cierre.getFecha()!=null;
  if(!valido)throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
 }
}
