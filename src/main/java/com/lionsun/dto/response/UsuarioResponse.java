package com.lionsun.dto.response;

import com.lionsun.enums.RolUsuario;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response de usuario hacia frontend
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioResponse {

    private Integer id;

    private String nombre;

    private String username;

    private RolUsuario rol;

    private Boolean activo;
}
