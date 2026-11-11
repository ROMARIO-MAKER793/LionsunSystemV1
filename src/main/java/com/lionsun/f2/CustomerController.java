package com.lionsun.f2;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clientes")
public class CustomerController {
    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @GetMapping
    public List<CustomerService.View> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        return service.list(page, size);
    }

    @GetMapping("/{id}")
    public CustomerService.View get(@PathVariable Integer id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<String> create(@RequestHeader("Idempotency-Key") String key,
                                         @Valid @RequestBody CustomerService.Create request) {
        return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON)
                .body(service.create(key, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<String> edit(@PathVariable Integer id,
                                       @RequestHeader("Idempotency-Key") String key,
                                       @Valid @RequestBody CustomerService.Edit request) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(service.edit(id, key, request));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<String> state(@PathVariable Integer id,
                                        @RequestHeader("Idempotency-Key") String key,
                                        @Valid @RequestBody CustomerService.State request) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(service.state(id, key, request));
    }
}