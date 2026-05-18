package com.lionsun.services;

import java.util.List;

import com.lionsun.dto.request.ClienteCreateRequest;
import com.lionsun.dto.request.ClienteUpdateRequest;
import com.lionsun.dto.response.ClienteResponse;


public interface ClienteService {
	
	 ClienteResponse registrarCliente(ClienteCreateRequest request);

	 ClienteResponse actualizarCliente( Integer id,ClienteUpdateRequest request);

	 ClienteResponse obtenerClientePorId(Integer id);

	 ClienteResponse obtenerClientePorDocumento(String documento);
	 
	 List<ClienteResponse> listarClientes();

	 List<ClienteResponse> listarClientesActivos();
 
	 List<ClienteResponse> buscarClientesPorNombre(String nombre);

	 void desactivarCliente(Integer id);

	 void activarCliente(Integer id);
}
