package com.lionsun.unit;

import com.lionsun.clientes.dto.CambiarEstadoClienteRequest;
import com.lionsun.clientes.dto.ClienteResponse;
import com.lionsun.clientes.dto.CrearClienteRequest;
import com.lionsun.clientes.dto.EditarClienteRequest;
import com.lionsun.clientes.dto.ReciboClienteResponse;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.clientes.mapper.ClienteMapper;
import jakarta.validation.Validation;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class ClienteContratoTest {
    @Test
    void mapperConservaDatosVersionEInstantesSinModificarLaEntidad() {
        var created = Instant.parse("2026-11-10T12:00:00.123456Z");
        var updated = Instant.parse("2026-11-11T12:00:00.654321Z");
        var entity = Cliente.builder().id(7).nombre("Niño Álvarez").documento(null).telefono("123")
                .direccion("Lima").activo(false).version(2L).creadoEn(created).actualizadoEn(updated).build();
        var response = new ClienteMapper().toResponse(entity);
        assertEquals(new ClienteResponse(7, "Niño Álvarez", null, "123", "Lima", false, 2L, created, updated), response);
        entity.setNombre("Cambio posterior");
        assertEquals("Niño Álvarez", response.nombre());
    }

    @Test
    void reciboConservaElJsonDeF2IncluyendoNulosYFechas() {
        var response = new ClienteResponse(7, "Niño Álvarez", null, "123", "Lima", true, 2L,
                Instant.parse("2026-11-10T12:00:00Z"), null);
        String expected = "{\"contrato\":1,\"operacionId\":8,\"cliente\":{\"id\":7,\"nombre\":\"Niño Álvarez\","
                + "\"documento\":null,\"telefono\":\"123\",\"direccion\":\"Lima\",\"activo\":true,\"version\":2,"
                + "\"creadoEn\":\"2026-11-10T12:00:00Z\",\"actualizadoEn\":null}}";
        assertEquals(expected, JsonMapper.builder().build().writeValueAsString(new ReciboClienteResponse(1, 8, response)));
    }

    @Test
    void requestsConservanLongitudesVersionMotivoYEstadoObligatorios() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(new CrearClienteRequest("Niño", null, null, null)).isEmpty());
            assertEquals(4, validator.validate(new CrearClienteRequest(
                    "x".repeat(101), "x".repeat(21), "x".repeat(21), "x".repeat(151))).size());
            assertEquals(Set.of("version", "motivo"), validator.validate(
                    new EditarClienteRequest("Cliente", null, null, null, null, " ")).stream()
                    .map(violation -> violation.getPropertyPath().toString()).collect(Collectors.toSet()));
            assertEquals(Set.of("activo", "version", "motivo"), validator.validate(
                    new CambiarEstadoClienteRequest(null, -1L, " ")).stream()
                    .map(violation -> violation.getPropertyPath().toString()).collect(Collectors.toSet()));
            assertTrue(validator.validate(new CambiarEstadoClienteRequest(false, 0L, "Motivo válido")).isEmpty());
        }
    }
}
