package com.lionsun.dto.request;

import com.lionsun.enums.RolUsuario;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para crear un usuario del sistema
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioCreateRequest {

    private String nombre;

    private String username;

    private String password;

    private RolUsuario rol;
}
