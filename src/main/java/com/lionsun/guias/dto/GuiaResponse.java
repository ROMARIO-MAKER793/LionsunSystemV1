package com.lionsun.guias.dto;
import java.math.BigDecimal;
import java.time.LocalDate;
public record GuiaResponse(Integer id,String numeroGuia,Integer clienteId,Integer vendedorId,
 LocalDate fechaEntrega,Integer cantidadDocenas,BigDecimal importeInicial,BigDecimal saldoInicial,
 String observaciones,com.lionsun.guias.entity.OrigenVenta origen,Long version,
 BigDecimal importeVigente,BigDecimal saldoPendiente) {}
