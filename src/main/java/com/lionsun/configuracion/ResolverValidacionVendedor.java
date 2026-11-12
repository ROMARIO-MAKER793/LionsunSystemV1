package com.lionsun.configuracion;

import com.lionsun.identidad.controller.UsuarioController;
import com.lionsun.identidad.dto.CrearVendedorRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver;

/** No entrega la excepción original al logging interno de Spring, ni siquiera en DEBUG. */
public final class ResolverValidacionVendedor extends DefaultHandlerExceptionResolver {
    private static final Set<String> CAMPOS = Set.of("nombre", "username", "password");
    private static final Set<String> CODIGOS = Set.of("NotBlank", "NotNull", "Size", "Pattern");

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response,
            Object handler, Exception exception) {
        if (!(exception instanceof MethodArgumentNotValidException invalid)
                || invalid.getParameter().getParameterType() != CrearVendedorRequest.class
                || invalid.getParameter().getDeclaringClass() != UsuarioController.class) {
            return null;
        }
        // No target, rejectedValue, arguments, defaultMessage, source ni causa original.
        // También protege el detector de desconexiones y la rama response.isCommitted().
        var safeErrors = new BeanPropertyBindingResult(null, "crearVendedorRequest");
        for (ObjectError error : invalid.getBindingResult().getAllErrors()) {
            String code = CODIGOS.contains(error.getCode() == null ? "" : error.getCode())
                    ? error.getCode() : "Validacion";
            if (error instanceof FieldError field) {
                String name = CAMPOS.contains(field.getField()) ? field.getField() : "campo";
                safeErrors.addError(new FieldError("crearVendedorRequest", name, null,
                        false, new String[]{code}, null, null));
            } else {
                safeErrors.addError(new ObjectError("crearVendedorRequest", new String[]{code}, null, null));
            }
        }
        var safeException = new MethodArgumentNotValidException(invalid.getParameter(), safeErrors);
        return super.resolveException(request, response, handler, safeException);
    }
}
