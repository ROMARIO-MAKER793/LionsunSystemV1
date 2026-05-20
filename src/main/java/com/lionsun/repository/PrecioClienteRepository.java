package com.lionsun.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.PrecioCliente;

public interface PrecioClienteRepository extends JpaRepository<PrecioCliente, Integer>{
	
	Optional<PrecioCliente> findByClienteIdAndProductoId(Integer clienteId , Integer productoId);
	
	List<PrecioCliente> findByClienteId(Integer clienteId);
	
	List<PrecioCliente> findByProductoId(Integer productoId);
	
	boolean existsByClienteIdAndProductoId(Integer clienteId , Integer productoId);

}
