package com.lionsun.f2;

import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.service.ComandoCanonico;
import com.lionsun.operaciones.service.EjecutorOperacion;
import com.lionsun.entity.Cliente;
import com.lionsun.repository.UsuarioRepository;
import jakarta.validation.constraints.*;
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
public class CustomerService {
    public record Create(@NotBlank @Size(max = 100) String nombre,
                         @Size(max = 20) String documento,
                         @Size(max = 20) String telefono,
                         @Size(max = 150) String direccion) {}

    public record Edit(@NotBlank @Size(max = 100) String nombre,
                       @Size(max = 20) String documento,
                       @Size(max = 20) String telefono,
                       @Size(max = 150) String direccion,
                       @NotNull @PositiveOrZero Long version,
                       @NotBlank @Size(max = 1000) String motivo) {}

    public record State(@NotNull Boolean activo,
                        @NotNull @PositiveOrZero Long version,
                        @NotBlank @Size(max = 1000) String motivo) {}

    public record View(Integer id, String nombre, String documento, String telefono, String direccion,
                       Boolean activo, Long version, Instant creadoEn, Instant actualizadoEn) {}

    public record Receipt(int contrato, Integer operacionId, View cliente) {}

    private final CustomerRepository customers;
    private final HistorialCambioRepository history;
    private final UsuarioRepository users;
    private final EjecutorOperacion executor;
    private final Clock clock;
    private final JsonMapper json = JsonMapper.builder().build();

    public CustomerService(CustomerRepository customers, HistorialCambioRepository history, UsuarioRepository users,
                           EjecutorOperacion executor, Clock clock) {
        this.customers = customers;
        this.history = history;
        this.users = users;
        this.executor = executor;
        this.clock = clock;
    }

    public String create(String key, Create request) {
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

    public String edit(Integer id, String key, Edit request) {
        String name = required(request.nombre());
        String document = text(request.documento());
        String phone = text(request.telefono());
        String address = text(request.direccion());
        String reason = required(request.motivo());
        return executor.execute(actor(), "EDITAR_CLIENTE", key,
                ComandoCanonico.hash("EDITAR_CLIENTE", id, request.version(), name, document, phone, address, reason),
                reason, operation -> {
                    var customer = locked(id, request.version());
                    String before = json.writeValueAsString(view(customer));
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
    public String state(Integer id, String key, State request) {
        String reason = required(request.motivo());
        return executor.execute(actor(), "ESTADO_CLIENTE", key,
                ComandoCanonico.hash("ESTADO_CLIENTE", id, request.version(), request.activo(), reason),
                reason, operation -> {
                    var customer = locked(id, request.version());
                    String before = json.writeValueAsString(view(customer));
                    customer.setActivo(request.activo());
                    customer.setActualizadoEn(now());
                    customers.flush();
                    return audit(operation, before, customer);
                });
    }

    @Transactional(readOnly = true)
    public View get(Integer id) {
        return view(customers.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente inexistente")));
    }

    @Transactional(readOnly = true)
    public List<View> list(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paginacion invalida");
        }
        return customers.findAll(PageRequest.of(page, size, Sort.by("id")))
                .stream().map(CustomerService::view).toList();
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
        View after = view(customer);
        var entry = new HistorialCambio();
        entry.setOperacionId(operation.getId());
        entry.setClienteId(customer.getId());
        entry.setAntes(before);
        entry.setDespues(json.writeValueAsString(after));
        history.saveAndFlush(entry);
        return json.writeValueAsString(new Receipt(1, operation.getId(), after));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    static View view(Cliente customer) {
        return new View(customer.getId(), customer.getNombre(), customer.getDocumento(), customer.getTelefono(),
                customer.getDireccion(), customer.getActivo(), customer.getVersion(),
                customer.getCreadoEn(), customer.getActualizadoEn());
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
