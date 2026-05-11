package com.lionsun.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response del cliente hacia el frontend
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClienteResponse {

    private Integer id;

    private String documento;

    private String nombre;

    private String telefono;

    private String direccion;

    private Boolean activo;
}