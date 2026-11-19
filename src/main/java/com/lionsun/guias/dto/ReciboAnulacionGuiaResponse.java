package com.lionsun.guias.dto;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
public record ReciboAnulacionGuiaResponse(int version,Integer operacionId,Integer guiaId,Integer clienteId,
 String numeroGuia,Integer actorId,String motivo,Instant registradoEn,LocalDate fechaEfectiva,
 Long versionAnterior,Long versionFinal,BigDecimal obligacionAnterior,Integer ajusteId,BigDecimal importeAjuste,
 List<Compensacion> compensaciones,BigDecimal creditoLiberado,BigDecimal obligacionFinal,BigDecimal saldoFinal) {
 public record Compensacion(Integer compensacionId,Integer aplicacionId,Integer pagoId,BigDecimal monto) {}
}
