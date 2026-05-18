package com.lionsun.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.Cliente;

import java.util.List;
import java.util.Optional;


public interface ClienteRepository  extends JpaRepository<Cliente, Integer>{
	
	Optional<Cliente> findByDocumento(String documento);
	
	boolean existsByDocumento(String documento);
	
	List<Cliente> findByActivoTrue();
	
	List<Cliente> findByNombreContainingIgnoreCase(String nombre);
}
