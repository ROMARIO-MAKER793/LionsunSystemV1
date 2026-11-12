package com.lionsun.configuracion;

import com.lionsun.identidad.dto.CrearVendedorRequest;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver;

/** Conserva los resolvers existentes; solo antepone la protección del alta de vendedor. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ConfiguracionErroresValidacion implements WebMvcConfigurer {
    @Override
    public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
        for (int i = 0; i < resolvers.size(); i++) {
            if (resolvers.get(i).getClass() == DefaultHandlerExceptionResolver.class) {
                resolvers.add(i, new ResolverValidacionVendedor());
                return;
            }
        }
        throw new IllegalStateException("No se encontró el resolver MVC esperado para "
                + CrearVendedorRequest.class.getSimpleName());
    }
}
