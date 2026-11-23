package com.lionsun.clientes.service.impl;

import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.service.ComandoCanonico;
import com.lionsun.operaciones.service.EjecutorOperacion;
import com.lionsun.clientes.dto.CambiarEstadoClienteRequest;
import com.lionsun.clientes.dto.ClienteResponse;
import com.lionsun.clientes.dto.CrearClienteRequest;
import com.lionsun.clientes.dto.EditarClienteRequest;
import com.lionsun.clientes.dto.ReciboClienteResponse;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.clientes.mapper.ClienteMapper;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.service.ClienteService;
import com.lionsun.identidad.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR')")
public class ClienteServiceImpl implements ClienteService {
    private final ClienteRepository customers;
    private final HistorialCambioRepository history;
    private final UsuarioRepository users;
    private final EjecutorOperacion executor;
    private final Clock clock;
    private final ClienteMapper mapper;
    private final JsonMapper json = JsonMapper.builder().build();

    public ClienteServiceImpl(ClienteRepository customers, HistorialCambioRepository history, UsuarioRepository users,
                              EjecutorOperacion executor, Clock clock, ClienteMapper mapper) {
        this.customers = customers;
        this.history = history;
        this.users = users;
        this.executor = executor;
        this.clock = clock;
        this.mapper = mapper;
    }

    @Override
    public String crear(String key, CrearClienteRequest request) {
        String name = required(request.nombre());
        String document = text(request.documento());
        String phone = text(request.telefono());
        String address = text(request.direccion());
        return executor.execute(actor(), "CREAR_CLIENTE", key,
                ComandoCanonico.hash("CREAR_CLIENTE", name, document, phone, address), null, operation -> {
                    var customer = Cliente.builder().nombre(name).documento(document).telefono(phone)
                            .direccion(address).activo(true).creadoEn(now()).build();
                    customers.saveAndFlush(customer);
                    return audit(operation, null, customer);
                });
    }

    @Override
    public String editar(Integer id, String key, EditarClienteRequest request) {
        String name = required(request.nombre());
        String document = text(request.documento());
        String phone = text(request.telefono());
        String address = text(request.direccion());
        String reason = required(request.motivo());
        return executor.execute(actor(), "EDITAR_CLIENTE", key,
                ComandoCanonico.hash("EDITAR_CLIENTE", id, request.version(), name, document, phone, address, reason),
                reason, operation -> {
                    var customer = locked(id, request.version());
                    String before = json.writeValueAsString(mapper.toResponse(customer));
                    customer.setNombre(name);
                    customer.setDocumento(document);
                    customer.setTelefono(phone);
                    customer.setDireccion(address);
                    customer.setActualizadoEn(now());
                    customers.flush();
                    return audit(operation, before, customer);
                });
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Override
    public String cambiarEstado(Integer id, String key, CambiarEstadoClienteRequest request) {
        String reason = required(request.motivo());
        return executor.execute(actor(), "ESTADO_CLIENTE", key,
                ComandoCanonico.hash("ESTADO_CLIENTE", id, request.version(), request.activo(), reason),
                reason, operation -> {
                    var customer = locked(id, request.version());
                    String before = json.writeValueAsString(mapper.toResponse(customer));
                    customer.setActivo(request.activo());
                    customer.setActualizadoEn(now());
                    customers.flush();
                    return audit(operation, before, customer);
                });
    }

    @Transactional(readOnly = true)
    @Override
    @PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
    public ClienteResponse obtener(Integer id) {
        return mapper.toResponse(customers.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente inexistente")));
    }

    @Transactional(readOnly = true)
    @Override
    @PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
    public List<ClienteResponse> listar(int page, int size, String nombre, String dni) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paginacion invalida");
        }
        String name = text(nombre);
        String document = text(dni);
        var pagination = PageRequest.of(page, size, Sort.by("id"));
        if (name == null && document == null) {
            return customers.findAll(pagination).stream().map(mapper::toResponse).toList();
        }
        return customers.buscar(name, document, pagination).stream().map(mapper::toResponse).toList();
    }

    private Integer actor() {
        String name = SecurityContextHolder.getContext().getAuthentication().getName();
        return users.findByUsername(name).filter(user -> Boolean.TRUE.equals(user.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }

    private Cliente locked(Integer id, Long version) {
        var customer = customers.lockById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente inexistente"));
        if (!Objects.equals(version, customer.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Version desactualizada");
        }
        return customer;
    }

    private String audit(Operacion operation, String before, Cliente customer) {
        ClienteResponse after = mapper.toResponse(customer);
        var entry = new HistorialCambio();
        entry.setOperacionId(operation.getId());
        entry.setClienteId(customer.getId());
        entry.setAntes(before);
        entry.setDespues(json.writeValueAsString(after));
        history.saveAndFlush(entry);
        return json.writeValueAsString(new ReciboClienteResponse(1, operation.getId(), after));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static String text(String value) {
        return ComandoCanonico.text(value);
    }

    private static String required(String value) {
        String result = text(value);
        if (result == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Texto obligatorio");
        }
        return result;
    }
}
