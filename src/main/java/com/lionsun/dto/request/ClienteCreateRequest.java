package com.lionsun.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para registrar un cliente en el sistema
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClienteCreateRequest {

    private String documento;

    private String nombre;

    private String telefono;

    private String direccion;
}
 