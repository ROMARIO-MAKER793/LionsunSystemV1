package com.lionsun.services;

import java.util.List;
import com.lionsun.entity.Cliente;

public interface ClienteService {
	
	Cliente registrarCliente(Cliente cliente);
	
	Cliente actualizarCliente(Integer id, Cliente cliente);
	
	Cliente obtenerClientePorId(Integer id);
	
	Cliente obtenerClientePorDocumento(String documento);
	
	List<Cliente> listarClientes();
	
	List<Cliente> listarClientesActivos();
	
	List<Cliente> buscarClientePorNombre(String nombre);
	
	void desactivarCliente(Integer id);
	
	void activarCliente(Integer id);
}
