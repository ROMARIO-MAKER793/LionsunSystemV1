package com.lionsun.cobranzas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreditoResponse(Integer clienteId, BigDecimal creditoDisponibleTotal,
        List<PagoFuente> content, int page, int size, boolean hasNext) {
    public record PagoFuente(Integer pagoId, String codigoPago, Integer cobranzaId,
            Integer operacionId, LocalDate fechaPago, BigDecimal montoOriginal,
            BigDecimal aplicadoNeto, BigDecimal disponible) {}
}
