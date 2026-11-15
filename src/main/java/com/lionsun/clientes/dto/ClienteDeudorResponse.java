package com.lionsun.clientes.dto;
import java.math.BigDecimal;
public record ClienteDeudorResponse(Integer clienteId,String nombre,boolean activo,
 BigDecimal deudaPendienteTotal,long cantidadGuiasPendientes) {}
