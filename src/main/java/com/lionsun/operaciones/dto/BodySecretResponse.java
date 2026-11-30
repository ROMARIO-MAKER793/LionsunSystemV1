package com.lionsun.operaciones.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BodySecretResponse(String codigo, String nombre, String moneda, Instant consultadoEn,
        List<Empresa> empresas, BigDecimal deudaTotal) {
    public record Empresa(Integer clienteId, String razonSocial, String documento,
            BigDecimal deudaPendiente, BigDecimal creditoDisponible) {}
}
