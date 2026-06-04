package com.lionsun.service.impl;

import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.UsuarioCreateRequest;
import com.lionsun.dto.request.UsuarioUpdateRequest;
import com.lionsun.dto.response.UsuarioResponse;
import com.lionsun.enums.RolUsuario;
import com.lionsun.mapper.UsuarioMapper;
import com.lionsun.repository.UsuarioRepository;
import com.lionsun.services.UsuarioService;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService{
	
	
	private final UsuarioRepository usuarioRepository;
	
	private final UsuarioMapper usuarioMapper;
	
	private final PasswordEncoder passwordEncoder;
	
	
	@Override
	public UsuarioResponse registrarUsuario(UsuarioCreateRequest request) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public UsuarioResponse actualizarUsuario(Integer id, UsuarioUpdateRequest request) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public UsuarioResponse obtenerUsuarioPorId(Integer id) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public UsuarioResponse obtenerPorUsername(String username) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<UsuarioResponse> listarUsuarios() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<UsuarioResponse> listarUsuarioActivos() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<UsuarioResponse> listarPorRol(RolUsuario rol) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public void desactivarUsuario(Integer id) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void activarUsuario(Integer id) {
		// TODO Auto-generated method stub
		
	}

	

}
