package com.lionsun.guias.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ReciboCorreccionImporteResponse(int version,Integer operacionId,GuiaResponse guia,
 Integer clienteId,Integer actorId,String motivo,BigDecimal importeAnterior,BigDecimal nuevoImporte,
 BigDecimal diferencia,Integer ajusteId,BigDecimal aplicadoAnterior,BigDecimal aplicadoFinal,
 BigDecimal saldoPendienteFinal,List<Compensacion> compensaciones,BigDecimal creditoLiberado,
 LocalDate fechaEfectiva,Instant registradoEn,Long versionGuia) {
 public record Compensacion(Integer compensacionId,Integer aplicacionId,Integer pagoId,BigDecimal monto) {}
}
