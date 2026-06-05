package com.lionsun.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.UsuarioCreateRequest;
import com.lionsun.dto.request.UsuarioUpdateRequest;
import com.lionsun.dto.response.UsuarioResponse;
import com.lionsun.entity.Usuario;

@Component
public class UsuarioMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public Usuario toEntity(
            UsuarioCreateRequest request) {

        return Usuario.builder()
                .nombre(request.getNombre())
                .username(request.getUsername())
                .rol(request.getRol())
                .activo(true)
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public UsuarioResponse toResponse(
            Usuario usuario) {

        return UsuarioResponse.builder()
                .id(usuario.getId())
                .nombre(usuario.getNombre())
                .username(usuario.getUsername())
                .rol(usuario.getRol())
                .activo(usuario.getActivo())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            UsuarioUpdateRequest request,
            Usuario usuario) {

        usuario.setNombre(request.getNombre());
        usuario.setUsername(request.getUsername());
        usuario.setRol(request.getRol());
        //usuario.setActivo(request.getActivo());
    }
}