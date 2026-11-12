package com.lionsun.unit;

import ch.qos.logback.classic.Level;
import com.lionsun.configuracion.ConfiguracionErroresValidacion;
import com.lionsun.configuracion.ResolverValidacionVendedor;
import com.lionsun.identidad.controller.UsuarioController;
import com.lionsun.identidad.dto.CrearVendedorRequest;
import com.lionsun.testsupport.CapturaLogs;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver;
import static org.junit.jupiter.api.Assertions.*;

class ResolverValidacionVendedorTest {
    private MethodArgumentNotValidException invalid(String secret) throws Exception {
        var target = new CrearVendedorRequest("Prueba", "seller.test", secret);
        var errors = new BeanPropertyBindingResult(target, "crearVendedorRequest");
        errors.addError(new FieldError("crearVendedorRequest", "password", secret,
                false, new String[]{"Size"}, new Object[]{secret}, secret));
        return new MethodArgumentNotValidException(new MethodParameter(
                UsuarioController.class.getMethod("create", CrearVendedorRequest.class), 0), errors);
    }

    @Test void warnYDebugNoRecibenValoresArgumentosMensajesNiExcepcionOriginal() throws Exception {
        for (Level level : List.of(Level.WARN, Level.DEBUG)) {
            try (var logs = new CapturaLogs(level)) {
                // Incluye frases que activarían el logging de DisconnectedClientHelper.
                for (String secret : List.of(UUID.randomUUID().toString(), "broken pipe", "connection reset by peer")) {
                    var exception = invalid(secret);
                    var response = new MockHttpServletResponse();
                    var result = new ResolverValidacionVendedor().resolveException(
                            new MockHttpServletRequest(), response, null, exception);
                    assertNotNull(result);
                    assertTrue(result.isEmpty());
                    assertEquals(400, response.getStatus());
                    assertEquals("Invalid request content.", response.getErrorMessage());
                    logs.verificarAusencia(List.of(secret));
                    assertTrue(logs.contiene("password"));
                    assertTrue(logs.contiene("Size"));
                    logs.limpiar();
                }
            }
        }
    }

    @Test void respuestaComprometidaConservaEstadoCabecerasYCuerpoSinFiltrar() throws Exception {
        String secret = UUID.randomUUID().toString();
        try (var logs = new CapturaLogs(Level.DEBUG)) {
            var response = new MockHttpServletResponse();
            response.setStatus(202);
            response.setHeader("X-Prueba", "conservada");
            response.getWriter().write("respuesta previa");
            response.flushBuffer();
            assertNotNull(new ResolverValidacionVendedor().resolveException(
                    new MockHttpServletRequest(), response, null, invalid(secret)));
            assertEquals(202, response.getStatus());
            assertEquals("conservada", response.getHeader("X-Prueba"));
            assertEquals("respuesta previa", response.getContentAsString());
            assertTrue(logs.contiene("response committed already"));
            assertTrue(logs.contiene("password"));
            logs.verificarAusencia(List.of(secret));
        }
    }

    @Test void fallbackDebugSinCategoriaWarnTambienUsaLaCopiaSegura() throws Exception {
        String secret = UUID.randomUUID().toString();
        var resolver = new ResolverValidacionVendedor();
        resolver.setWarnLogCategory(null);
        try (var logs = new CapturaLogs(Level.DEBUG)) {
            assertNotNull(resolver.resolveException(new MockHttpServletRequest(),
                    new MockHttpServletResponse(), null, invalid(secret)));
            assertTrue(logs.contiene("Resolved"));
            assertTrue(logs.contiene("password"));
            assertTrue(logs.contiene("Size"));
            logs.verificarAusencia(List.of(secret));
        }
    }

    @Test void camposYCodigosDesconocidosYErroresGlobalesNoIntroducenEntradaEnLogs() throws Exception {
        String secret = UUID.randomUUID().toString();
        var exception = invalid(secret);
        exception.getBindingResult().addError(new FieldError(secret, secret, secret,
                false, new String[]{secret}, new Object[]{secret}, secret));
        exception.getBindingResult().addError(new ObjectError(secret, new String[]{secret},
                new Object[]{secret}, secret));
        try (var logs = new CapturaLogs(Level.DEBUG)) {
            new ResolverValidacionVendedor().resolveException(new MockHttpServletRequest(),
                    new MockHttpServletResponse(), null, exception);
            logs.verificarAusencia(List.of(secret));
            assertTrue(logs.contiene("Validacion"));
            assertTrue(logs.contiene("campo"));
        }
    }

    @Test void excepcionesAjenasNoSeResuelvenNiModifican() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var resolver = new ResolverValidacionVendedor();
        assertNull(resolver.resolveException(request, response, null, new IllegalArgumentException("Prueba")));
        var errors = new BeanPropertyBindingResult(null, "otro");
        var unrelated = new MethodArgumentNotValidException(new MethodParameter(
                OtroController.class.getMethod("create", String.class), 0), errors);
        assertNull(resolver.resolveException(request, response, null, unrelated));
        var sameDtoElsewhere = new MethodArgumentNotValidException(new MethodParameter(
                OtroController.class.getMethod("createVendedor", CrearVendedorRequest.class), 0), errors);
        assertNull(resolver.resolveException(request, response, null, sameDtoElsewhere));
        assertEquals(200, response.getStatus());
        assertFalse(response.isCommitted());
    }

    @Test void extensionMantieneOrdenYResolversOriginalesConUnaSolaProteccion() {
        var original = new DefaultHandlerExceptionResolver();
        HandlerExceptionResolver other = (request, response, handler, ex) -> null;
        var resolvers = new ArrayList<HandlerExceptionResolver>(List.of(other, original));
        new ConfiguracionErroresValidacion().extendHandlerExceptionResolvers(resolvers);
        assertSame(other, resolvers.get(0));
        assertInstanceOf(ResolverValidacionVendedor.class, resolvers.get(1));
        assertSame(original, resolvers.get(2));
        assertEquals(1, resolvers.stream().filter(r -> r instanceof ResolverValidacionVendedor).count());
    }

    public static class OtroController {
        public void create(String request) {}
        public void createVendedor(CrearVendedorRequest request) {}
    }
}
