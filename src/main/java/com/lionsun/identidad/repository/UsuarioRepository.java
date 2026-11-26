package com.lionsun.identidad.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.identidad.entity.Usuario;
import com.lionsun.identidad.entity.RolUsuario;
import com.lionsun.identidad.dto.EstadoAutenticacion;

public interface UsuarioRepository  extends JpaRepository<Usuario, Integer>{
		
	Optional<Usuario> findByUsername(String username);

    Optional<EstadoAutenticacion> findEstadoAutenticacionByUsername(String username);
	
	boolean existsByUsername(String username);
	
	List<Usuario> findByActivoTrue();
	
	List<Usuario> findByRol(RolUsuario rol);

}
