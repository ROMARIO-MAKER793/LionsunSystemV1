package com.lionsun.cobranzas.dto;
import java.math.BigDecimal; import java.time.LocalDate;
public record AplicacionConsultaResponse(Integer aplicacionId,Integer guiaId,String numeroGuia,BigDecimal importeAplicado,LocalDate fechaAplicacion,Integer operacionId,
 String origen,Integer secuencia,Integer actorId,String tipoOperacion,java.time.Instant registradoEn,
 BigDecimal importeNeto,java.util.List<Compensacion> compensaciones) {
 public record Compensacion(Integer compensacionId,Integer operacionId,Integer actorId,
  LocalDate fechaEfectiva,java.time.Instant registradoEn,BigDecimal importe) {}
}
