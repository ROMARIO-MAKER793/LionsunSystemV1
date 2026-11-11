package com.lionsun.clientes.service;

import com.lionsun.clientes.dto.CambiarEstadoClienteRequest;
import com.lionsun.clientes.dto.ClienteResponse;
import com.lionsun.clientes.dto.CrearClienteRequest;
import com.lionsun.clientes.dto.EditarClienteRequest;
import java.util.List;

public interface ClienteService {
    String crear(String key, CrearClienteRequest request);
    String editar(Integer id, String key, EditarClienteRequest request);
    String cambiarEstado(Integer id, String key, CambiarEstadoClienteRequest request);
    ClienteResponse obtener(Integer id);
    List<ClienteResponse> listar(int page, int size, String nombre, String dni);
}
