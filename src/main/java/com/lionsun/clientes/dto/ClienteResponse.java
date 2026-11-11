package com.lionsun.clientes.dto;

import java.time.Instant;

public record ClienteResponse(Integer id, String nombre, String documento, String telefono, String direccion,
                              Boolean activo, Long version, Instant creadoEn, Instant actualizadoEn) {}
