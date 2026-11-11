package com.lionsun.configuracion;

import com.lionsun.entity.Cliente;
import com.lionsun.entity.Usuario;
import com.lionsun.f2.CustomerRepository;
import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.repository.OperacionRepository;
import com.lionsun.repository.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

/** Selección explícita del modelo habilitado; las finanzas antiguas siguen inactivas. */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = {UsuarioRepository.class, CustomerRepository.class,
        OperacionRepository.class, HistorialCambioRepository.class},
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = {
                "com\\.lionsun\\.repository\\.(?!UsuarioRepository$).*",
                "com\\.lionsun\\.f2\\.(?!CustomerRepository$).*",
                "com\\.lionsun\\.operaciones\\.repository\\.(?!OperacionRepository$).*",
                "com\\.lionsun\\.auditoria\\.repository\\.(?!HistorialCambioRepository$).*"
        }))
public class ConfiguracionPersistencia {
    @Bean
    PersistenceManagedTypes persistenceManagedTypes() {
        return PersistenceManagedTypes.of(Usuario.class.getName(), Cliente.class.getName(),
                Operacion.class.getName(), HistorialCambio.class.getName());
    }
}
