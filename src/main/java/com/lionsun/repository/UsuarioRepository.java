package com.lionsun.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.Usuario;
import com.lionsun.enums.RolUsuario;

public interface UsuarioRepository  extends JpaRepository<Usuario, Integer>{
		
	Optional<Usuario> findByUsername(String username);
	
	boolean existsByUsername(String username);
	
	List<Usuario> findByActivoTrue();
	
	List<Usuario> findByRol(RolUsuario rol);

}
