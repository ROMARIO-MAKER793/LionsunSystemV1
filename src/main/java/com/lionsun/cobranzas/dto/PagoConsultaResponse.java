package com.lionsun.cobranzas.dto;
import java.math.BigDecimal; import java.time.LocalDate; import java.util.List;
import com.lionsun.cobranzas.entity.MetodoPago;
public record PagoConsultaResponse(Integer pagoId,String codigoPago,BigDecimal monto,MetodoPago metodoPago,LocalDate fechaPago,List<AplicacionConsultaResponse> aplicaciones,String estado,Reversion reversion) {
 public record Reversion(Integer reversionId,Integer operacionId,Integer actorId,String actorNombre,String motivo,LocalDate fechaEfectiva,java.time.Instant registradoEn) {}
}
