package com.lionsun.cobranzas.dto;
import java.math.BigDecimal; import java.time.LocalDate; import java.util.List;
import com.lionsun.cobranzas.entity.MetodoPago;
public record PagoConsultaResponse(Integer pagoId,String codigoPago,BigDecimal monto,MetodoPago metodoPago,LocalDate fechaPago,List<AplicacionConsultaResponse> aplicaciones) {}