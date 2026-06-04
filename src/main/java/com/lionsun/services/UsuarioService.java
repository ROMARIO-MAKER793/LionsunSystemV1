package com.lionsun.services;

import java.util.List;

import com.lionsun.dto.request.UsuarioCreateRequest;
import com.lionsun.dto.request.UsuarioUpdateRequest;
import com.lionsun.dto.response.UsuarioResponse;
import com.lionsun.enums.RolUsuario;

public interface UsuarioService {

    UsuarioResponse registrarUsuario(
            UsuarioCreateRequest request);

    UsuarioResponse actualizarUsuario(
            Integer id,
            UsuarioUpdateRequest request);

    UsuarioResponse obtenerUsuarioPorId(
            Integer id);

    UsuarioResponse obtenerPorUsername(
            String username);

    List<UsuarioResponse> listarUsuarios();

    List<UsuarioResponse> listarUsuarioActivos();

    List<UsuarioResponse> listarPorRol(
            RolUsuario rol);

    void desactivarUsuario(
            Integer id);

    void activarUsuario(
            Integer id);

}
