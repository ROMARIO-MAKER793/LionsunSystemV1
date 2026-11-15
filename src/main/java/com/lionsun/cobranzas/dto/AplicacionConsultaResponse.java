package com.lionsun.cobranzas.dto;
import java.math.BigDecimal; import java.time.LocalDate;
public record AplicacionConsultaResponse(Integer aplicacionId,Integer guiaId,String numeroGuia,BigDecimal importeAplicado,LocalDate fechaAplicacion,Integer operacionId) {}