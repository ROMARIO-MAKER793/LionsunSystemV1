package com.lionsun.identidad.controller;

import com.lionsun.identidad.dto.UsuarioResponse;
import com.lionsun.identidad.dto.CrearVendedorRequest;
import com.lionsun.identidad.service.UsuarioService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
public class UsuarioController {
    private final UsuarioService service;
    public UsuarioController(UsuarioService service) { this.service = service; }
    @GetMapping("/api/auth/me")
    public UsuarioResponse me(Principal principal) { return service.obtenerActual(principal.getName()); }
    @GetMapping("/api/auth/csrf")
    public CsrfToken csrf(CsrfToken token) { return token; }
    @GetMapping("/api/admin/usuarios")
    public List<UsuarioResponse> list() { return service.listar(); }
    @PostMapping("/api/admin/usuarios") @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse create(@RequestBody @Valid CrearVendedorRequest request) {
        return service.crearVendedor(request);
    }
    @PostMapping("/api/admin/usuarios/lectores") @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crearLector(@RequestBody @Valid CrearVendedorRequest request) {
        return service.crearLector(request);
    }
}
