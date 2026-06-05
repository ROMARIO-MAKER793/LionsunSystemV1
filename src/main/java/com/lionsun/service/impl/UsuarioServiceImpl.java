package com.lionsun.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.UsuarioCreateRequest;
import com.lionsun.dto.request.UsuarioUpdateRequest;
import com.lionsun.dto.response.UsuarioResponse;
import com.lionsun.entity.Usuario;
import com.lionsun.enums.RolUsuario;
import com.lionsun.exception.BusinessException;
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
	public UsuarioResponse registrarUsuario(
	        UsuarioCreateRequest request) {

	    /*
	    ========================================
	    VALIDAR USERNAME ÚNICO
	    ========================================
	    */

	    if (usuarioRepository.existsByUsername(
	            request.getUsername())) {

	        throw new BusinessException(
	                "Ya existe un usuario con username: "
	                        + request.getUsername());
	    }

	    /*
	    ========================================
	    MAPEAR REQUEST A ENTITY
	    ========================================
	    */

	    Usuario usuario =
	            usuarioMapper.toEntity(request);

	    /*
	    ========================================
	    GENERAR PASSWORD HASH
	    ========================================
	    */

	    usuario.setPasswordHash(
	            passwordEncoder.encode(
	                    request.getPassword()));

	    /*
	    ========================================
	    GUARDAR USUARIO
	    ========================================
	    */

	    Usuario usuarioGuardado =
	            usuarioRepository.save(usuario);

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return usuarioMapper.toResponse(
	            usuarioGuardado);
	}

	@Override
	public UsuarioResponse actualizarUsuario(
	        Integer id,
	        UsuarioUpdateRequest request) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA
	    ========================================
	    */

	    Usuario usuario =
	            usuarioRepository.findById(id)
	                    .orElseThrow(() ->
	                            new BusinessException(
	                                    "No existe un usuario con ID: "
	                                            + id));

	    /*
	    ========================================
	    VALIDAR USERNAME ÚNICO
	    ========================================
	    */

	    Optional<Usuario> usuarioExistente =
	            usuarioRepository.findByUsername(
	                    request.getUsername());

	    if (usuarioExistente.isPresent()
	            && !usuarioExistente.get().getId()
	                    .equals(id)) {

	        throw new BusinessException(
	                "Ya existe un usuario con username: "
	                        + request.getUsername());
	    }

	    /*
	    ========================================
	    ACTUALIZAR DATOS
	    ========================================
	    */

	    usuarioMapper.updateEntity(
	            request,
	            usuario);

	    /*
	    ========================================
	    ACTUALIZAR PASSWORD
	    ========================================
	    */

	    if (request.getPassword() != null
	            && !request.getPassword().isBlank()) {

	        usuario.setPasswordHash(
	                passwordEncoder.encode(
	                        request.getPassword()));
	    }

	    /*
	    ========================================
	    GUARDAR CAMBIOS
	    ========================================
	    */

	    Usuario usuarioActualizado =
	            usuarioRepository.save(
	                    usuario);

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return usuarioMapper.toResponse(
	            usuarioActualizado);
	}

	@Override
	public UsuarioResponse obtenerUsuarioPorId(
	        Integer id) {

	    /*
	    ========================================
	    BUSCAR USUARIO
	    ========================================
	    */

	    Usuario usuario =
	            usuarioRepository.findById(id)
	                    .orElseThrow(() ->
	                            new BusinessException(
	                                    "No existe un usuario con ID: "
	                                            + id));

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return usuarioMapper.toResponse(
	            usuario);
	}

	@Override
	public UsuarioResponse obtenerPorUsername(
	        String username) {

	    /*
	    ========================================
	    BUSCAR USUARIO
	    ========================================
	    */

	    Usuario usuario =
	            usuarioRepository.findByUsername(
	                    username)
	                    .orElseThrow(() ->
	                            new BusinessException(
	                                    "No existe un usuario con username: "
	                                            + username));

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return usuarioMapper.toResponse(
	            usuario);
	}
	
	@Override
	public List<UsuarioResponse> listarUsuarios() {

	    /*
	    ========================================
	    OBTENER USUARIOS
	    ========================================
	    */

	    List<Usuario> usuarios =
	            usuarioRepository.findAll();

	    /*
	    ========================================
	    MAPEAR A RESPONSE
	    ========================================
	    */

	    return usuarios.stream()
	            .map(usuarioMapper::toResponse)
	            .toList();
	}

	@Override
	public List<UsuarioResponse> listarUsuarioActivos() {

	    /*
	    ========================================
	    OBTENER USUARIOS ACTIVOS
	    ========================================
	    */

	    List<Usuario> usuarios =
	            usuarioRepository.findByActivoTrue();

	    /*
	    ========================================
	    MAPEAR A RESPONSE
	    ========================================
	    */

	    return usuarios.stream()
	            .map(usuarioMapper::toResponse)
	            .toList();
	}

	@Override
	public List<UsuarioResponse> listarPorRol(
	        RolUsuario rol) {

	    /*
	    ========================================
	    OBTENER USUARIOS POR ROL
	    ========================================
	    */

	    List<Usuario> usuarios =
	            usuarioRepository.findByRol(rol);

	    /*
	    ========================================
	    MAPEAR A RESPONSE
	    ========================================
	    */

	    return usuarios.stream()
	            .map(usuarioMapper::toResponse)
	            .toList();
	}

	@Override
	public void desactivarUsuario(
	        Integer id) {

	    /*
	    ========================================
	    BUSCAR USUARIO
	    ========================================
	    */

	    Usuario usuario =
	            usuarioRepository.findById(id)
	                    .orElseThrow(() ->
	                            new BusinessException(
	                                    "No existe un usuario con ID: "
	                                            + id));

	    /*
	    ========================================
	    DESACTIVAR USUARIO
	    ========================================
	    */

	    usuario.setActivo(false);

	    /*
	    ========================================
	    GUARDAR CAMBIOS
	    ========================================
	    */

	    usuarioRepository.save(usuario);
	}

	@Override
	public void activarUsuario(
	        Integer id) {

	    /*
	    ========================================
	    BUSCAR USUARIO
	    ========================================
	    */

	    Usuario usuario =
	            usuarioRepository.findById(id)
	                    .orElseThrow(() ->
	                            new BusinessException(
	                                    "No existe un usuario con ID: "
	                                            + id));

	    /*
	    ========================================
	    ACTIVAR USUARIO
	    ========================================
	    */

	    usuario.setActivo(true);

	    /*
	    ========================================
	    GUARDAR CAMBIOS
	    ========================================
	    */

	    usuarioRepository.save(usuario);
	}
	

}
