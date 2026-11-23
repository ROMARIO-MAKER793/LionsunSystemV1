package com.lionsun.identidad.service;

import com.lionsun.identidad.dto.CrearVendedorRequest;
import com.lionsun.identidad.dto.UsuarioResponse;
import java.util.List;

public interface UsuarioService {
    UsuarioResponse crearVendedor(CrearVendedorRequest request);
    UsuarioResponse crearLector(CrearVendedorRequest request);
    List<UsuarioResponse> listar();
    UsuarioResponse obtenerActual(String authenticatedName);
}
