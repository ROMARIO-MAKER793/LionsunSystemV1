package com.lionsun.guias.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Cálculo puro: no adquiere locks ni consulta historial. */
public final class PlanCompensacionGuia {
 private PlanCompensacionGuia() {}
 public record Aplicacion(int id,int pagoId,int operacionId,int secuencia,Instant instante,BigDecimal monto,BigDecimal compensado) {}
 public record Liberacion(int aplicacionId,int pagoId,BigDecimal monto) {}
 public static List<Liberacion> calcular(List<Aplicacion> aplicaciones,BigDecimal aplicado,BigDecimal nuevo) {
  var ids=new HashSet<Integer>();var netos=new HashMap<Integer,BigDecimal>();var suma=new BigDecimal("0.00");
  for(var a:aplicaciones) {
   if(!ids.add(a.id()) || a.secuencia()<=0 || a.instante()==null || exacto(a.monto()).signum()<=0 || exacto(a.compensado()).signum()<0)throw inconsistencia();
   var neto=a.monto().subtract(a.compensado());if(neto.signum()<0)throw inconsistencia();
   netos.put(a.id(),neto);suma=suma.add(neto);
  }
  if(suma.compareTo(exacto(aplicado))!=0 || aplicado.signum()<0 || exacto(nuevo).signum()<=0)throw inconsistencia();
  var restante=aplicado.subtract(nuevo).max(BigDecimal.ZERO);
  var orden=aplicaciones.stream().sorted(Comparator.comparing(Aplicacion::instante).thenComparingInt(Aplicacion::operacionId)
    .thenComparingInt(Aplicacion::secuencia).thenComparingInt(Aplicacion::id).reversed()).toList();
  var resultado=new ArrayList<Liberacion>();
  for(var a:orden) {
   if(restante.signum()==0)break;
   var monto=restante.min(netos.get(a.id()));if(monto.signum()==0)continue;
   resultado.add(new Liberacion(a.id(),a.pagoId(),monto));restante=restante.subtract(monto);
  }
  if(restante.signum()!=0)throw inconsistencia();return List.copyOf(resultado);
 }
 private static BigDecimal exacto(BigDecimal n) {
  if(n==null)throw inconsistencia();
  try{return n.setScale(2,RoundingMode.UNNECESSARY);}catch(ArithmeticException e){throw inconsistencia();}
 }
 private static ResponseStatusException inconsistencia(){return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);}
}
