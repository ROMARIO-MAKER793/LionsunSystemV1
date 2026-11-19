package com.lionsun.guias.dto;
import java.math.BigDecimal;
import java.time.LocalDate;
public record GuiaResponse(Integer id,String numeroGuia,Integer clienteId,Integer vendedorId,
 LocalDate fechaEntrega,Integer cantidadDocenas,BigDecimal importeInicial,BigDecimal saldoInicial,
 String observaciones,com.lionsun.guias.entity.OrigenVenta origen,Long version,
 BigDecimal importeVigente,BigDecimal saldoPendiente,String estado,Integer operacionAnulacionId,LocalDate fechaAnulacion) {
 public GuiaResponse(Integer id,String numeroGuia,Integer clienteId,Integer vendedorId,LocalDate fechaEntrega,
 Integer cantidadDocenas,BigDecimal importeInicial,BigDecimal saldoInicial,String observaciones,
 com.lionsun.guias.entity.OrigenVenta origen,Long version,BigDecimal importeVigente,BigDecimal saldoPendiente) {
  this(id,numeroGuia,clienteId,vendedorId,fechaEntrega,cantidadDocenas,importeInicial,saldoInicial,observaciones,
   origen,version,importeVigente,saldoPendiente,"VIGENTE",null,null);
 }
 public GuiaResponse anulada(Integer operacion,LocalDate fecha) {
  return new GuiaResponse(id,numeroGuia,clienteId,vendedorId,fechaEntrega,cantidadDocenas,importeInicial,saldoInicial,
   observaciones,origen,version,importeVigente,saldoPendiente,"ANULADA",operacion,fecha);
 }
}
