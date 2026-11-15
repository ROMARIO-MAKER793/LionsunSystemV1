package com.lionsun.clientes.controller;

import com.lionsun.clientes.dto.CambiarEstadoClienteRequest;
import com.lionsun.clientes.dto.ClienteResponse;
import com.lionsun.clientes.dto.CrearClienteRequest;
import com.lionsun.clientes.dto.EditarClienteRequest;
import com.lionsun.clientes.service.ClienteService;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clientes")
public class ClienteController {
    private final ClienteService service;
    private final com.lionsun.clientes.service.EstadoCuentaService cuentas;
    private final com.lionsun.clientes.service.DeudoresConsultaService deudores;

    public ClienteController(ClienteService service, com.lionsun.clientes.service.EstadoCuentaService cuentas, com.lionsun.clientes.service.DeudoresConsultaService deudores) {
        this.service = service;
        this.cuentas = cuentas;
        this.deudores = deudores;
    }
    @GetMapping("/deudores")
    public com.lionsun.clientes.dto.PaginaDeudoresResponse deudores(@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {return deudores.listar(page,size);}

    @GetMapping("/{clienteId}/estado-cuenta")
    public com.lionsun.clientes.dto.EstadoCuentaResponse estadoCuenta(@PathVariable Integer clienteId) {
        return cuentas.obtener(clienteId);
    }

    @GetMapping
    public List<ClienteResponse> listar(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "50") int size,
                                        @RequestParam(required = false) String nombre,
                                        @RequestParam(required = false) String dni) {
        return service.listar(page, size, nombre, dni);
    }

    @GetMapping("/{id}")
    public ClienteResponse obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    @PostMapping
    public ResponseEntity<String> crear(@RequestHeader("Idempotency-Key") String key,
                                         @Valid @RequestBody CrearClienteRequest request) {
        return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON)
                .body(service.crear(key, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<String> editar(@PathVariable Integer id,
                                       @RequestHeader("Idempotency-Key") String key,
                                       @Valid @RequestBody EditarClienteRequest request) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(service.editar(id, key, request));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<String> cambiarEstado(@PathVariable Integer id,
                                        @RequestHeader("Idempotency-Key") String key,
                                        @Valid @RequestBody CambiarEstadoClienteRequest request) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(service.cambiarEstado(id, key, request));
    }
}
