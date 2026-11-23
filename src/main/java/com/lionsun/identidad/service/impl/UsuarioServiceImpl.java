package com.lionsun.identidad.service.impl;

import com.lionsun.identidad.dto.UsuarioResponse;
import com.lionsun.identidad.entity.Usuario;
import com.lionsun.identidad.entity.RolUsuario;
import com.lionsun.identidad.mapper.UsuarioMapper;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.identidad.dto.CrearVendedorRequest;
import com.lionsun.identidad.service.UsuarioService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UsuarioServiceImpl implements UsuarioService {
    private final UsuarioRepository repository;
    private final UsuarioMapper mapper;
    private final PasswordEncoder encoder;
    public UsuarioServiceImpl(UsuarioRepository repository, UsuarioMapper mapper, PasswordEncoder encoder) {
        this.repository = repository; this.mapper = mapper; this.encoder = encoder;
    }
    static String normalizeUsername(String username) { return username.toLowerCase(Locale.ROOT); }
    static void validatePassword(String password) {
        if (password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("La contraseña requiere al menos 12 caracteres y como máximo 72 bytes UTF-8");
    }
    @Transactional @PreAuthorize("hasRole('ADMINISTRADOR')")
    public UsuarioResponse crearVendedor(CrearVendedorRequest request) {
        return crear(request, RolUsuario.VENDEDOR);
    }
    @Transactional @PreAuthorize("hasRole('ADMINISTRADOR')")
    public UsuarioResponse crearLector(CrearVendedorRequest request) {
        return crear(request, RolUsuario.LECTOR);
    }
    private UsuarioResponse crear(CrearVendedorRequest request, RolUsuario rol) {
        validatePassword(request.password());
        String username = normalizeUsername(request.username());
        if (repository.existsByUsername(username))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya existe");
        return mapper.toResponse(repository.saveAndFlush(Usuario.builder().nombre(request.nombre().trim())
                .username(username).passwordHash(encoder.encode(request.password()))
                .rol(rol).activo(true).build()));
    }
    @Transactional(readOnly = true) @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<UsuarioResponse> listar() { return repository.findAll().stream().map(mapper::toResponse).toList(); }
    @Transactional(readOnly = true) @PreAuthorize("isAuthenticated()")
    public UsuarioResponse obtenerActual(String authenticatedName) {
        return mapper.toResponse(repository.findByUsername(authenticatedName).orElseThrow());
    }
}
