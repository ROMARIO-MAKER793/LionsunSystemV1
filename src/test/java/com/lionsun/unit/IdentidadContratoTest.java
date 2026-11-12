package com.lionsun.unit;

import com.lionsun.identidad.dto.CrearVendedorRequest;
import jakarta.validation.Validation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IdentidadContratoTest {
    @Test void requestRedactaTodosLosDatosEnToString() {
        String secret = UUID.randomUUID().toString();
        var request = new CrearVendedorRequest("Prueba", "seller.test", secret);
        assertEquals("CrearVendedorRequest[REDACTED]", request.toString());
        assertFalse(request.toString().contains(secret));
    }

    @Test void conservaRestriccionesDelContratoDeEntrada() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(new CrearVendedorRequest("Prueba", "seller.test", "x".repeat(12))).isEmpty());
            assertTrue(validator.validate(new CrearVendedorRequest("Prueba", "seller.test", "x".repeat(72))).isEmpty());
            for (String secret : new String[]{null, "x".repeat(11), "x".repeat(73)}) {
                assertTrue(validator.validate(new CrearVendedorRequest("Prueba", "seller.test", secret))
                        .stream().anyMatch(v -> v.getPropertyPath().toString().equals("password")));
            }
            assertFalse(validator.validate(new CrearVendedorRequest(" ", "seller.test", "x".repeat(12))).isEmpty());
            assertFalse(validator.validate(new CrearVendedorRequest("Prueba", "bad username", "x".repeat(12))).isEmpty());
        }
    }
}
