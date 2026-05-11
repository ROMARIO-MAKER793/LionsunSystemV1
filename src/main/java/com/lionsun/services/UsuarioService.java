package com.lionsun.services;

import java.util.List;
import com.lionsun.entity.Usuario;
import com.lionsun.enums.RolUsuario;

public interface UsuarioService {
	
	Usuario registrarUsuario(Usuario usuario);
	
	Usuario actualizarUsuario(Integer id, Usuario usuario);
	
	Usuario obtenerUsuarioPorId(Integer id);
	
	Usuario obtenerPorUsername(String username);
	
	List<Usuario> listarUsuarios();
	
	List<Usuario> listarUsuarioActivos();	
	
	List<Usuario> listarPorRol(RolUsuario rol);
	
	void desactivarUsuario(Integer id);
	
	void activarUsuario(Integer id);
	
	
}
