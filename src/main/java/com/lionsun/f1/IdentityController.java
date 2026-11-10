package com.lionsun.f1;

import com.lionsun.dto.response.UsuarioResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
public class IdentityController {
    private final IdentityService service;
    public IdentityController(IdentityService service) { this.service = service; }
    @GetMapping("/api/auth/me")
    public UsuarioResponse me(Principal principal) { return service.me(principal.getName()); }
    @GetMapping("/api/auth/csrf")
    public CsrfToken csrf(CsrfToken token) { return token; }
    @GetMapping("/api/admin/usuarios")
    public List<UsuarioResponse> list() { return service.list(); }
    @PostMapping("/api/admin/usuarios") @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse create(@RequestBody @Valid IdentityService.CreateSeller request) {
        return service.createSeller(request);
    }
}
