package com.lionsun.cobranzas.dto;
import java.math.BigDecimal;
public record AplicacionManualRequest(Integer guiaId, BigDecimal monto) {}