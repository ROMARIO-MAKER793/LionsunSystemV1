package com.lionsun.f1;

import com.lionsun.dto.response.UsuarioResponse;
import com.lionsun.entity.Usuario;
import com.lionsun.enums.RolUsuario;
import com.lionsun.mapper.UsuarioMapper;
import com.lionsun.repository.UsuarioRepository;
import jakarta.validation.constraints.*;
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
public class IdentityService {
    private final UsuarioRepository repository;
    private final UsuarioMapper mapper;
    private final PasswordEncoder encoder;
    public IdentityService(UsuarioRepository repository, UsuarioMapper mapper, PasswordEncoder encoder) {
        this.repository = repository; this.mapper = mapper; this.encoder = encoder;
    }
    // The role is fixed by the service; responsible users are never supplied by callers.
    public record CreateSeller(@NotBlank @Size(max = 100) String nombre,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,50}") String username,
            @NotNull @Size(min = 12, max = 72) String password) {
        @Override public String toString() { return "CreateSeller[REDACTED]"; }
    }
    static String normalizeUsername(String username) { return username.toLowerCase(Locale.ROOT); }
    static void validatePassword(String password) {
        if (password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("La contraseña requiere al menos 12 caracteres y como máximo 72 bytes UTF-8");
    }
    @Transactional @PreAuthorize("hasRole('ADMINISTRADOR')")
    public UsuarioResponse createSeller(CreateSeller request) {
        validatePassword(request.password());
        String username = normalizeUsername(request.username());
        if (repository.existsByUsername(username))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya existe");
        return mapper.toResponse(repository.saveAndFlush(Usuario.builder().nombre(request.nombre().trim())
                .username(username).passwordHash(encoder.encode(request.password()))
                .rol(RolUsuario.VENDEDOR).activo(true).build()));
    }
    @Transactional(readOnly = true) @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<UsuarioResponse> list() { return repository.findAll().stream().map(mapper::toResponse).toList(); }
    @Transactional(readOnly = true) @PreAuthorize("isAuthenticated()")
    public UsuarioResponse me(String authenticatedName) {
        return mapper.toResponse(repository.findByUsername(authenticatedName).orElseThrow());
    }
}
