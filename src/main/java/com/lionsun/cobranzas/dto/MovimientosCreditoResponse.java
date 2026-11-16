package com.lionsun.cobranzas.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MovimientosCreditoResponse(Integer clienteId, List<Movimiento> content,
        int page, int size, boolean hasNext) {
    // Eventos originales: importe no es un delta de crédito ni debe sumarse como tal.
    public record Movimiento(String tipo, Integer referenciaId, Integer pagoId,
            String codigoPago, Integer cobranzaId, Integer guiaId, Integer aplicacionId,
            Integer operacionId, String tipoOperacion, Integer actorId,
            LocalDate fechaEfectiva, Instant registradoEn, BigDecimal importe) {}
}
