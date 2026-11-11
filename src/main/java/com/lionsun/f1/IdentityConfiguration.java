package com.lionsun.f1;

import com.lionsun.entity.Usuario;
import com.lionsun.mapper.UsuarioMapper;
import com.lionsun.repository.UsuarioRepository;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Explicit slice: legacy repositories, controllers and entities remain inactive. */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@Import(UsuarioMapper.class)
@EnableJpaRepositories(basePackageClasses = UsuarioRepository.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                pattern = "com\\.lionsun\\.repository\\.(?!UsuarioRepository$).*"))
public class IdentityConfiguration {
    @Bean
    PersistenceManagedTypes persistenceManagedTypes() {
        return PersistenceManagedTypes.of(Usuario.class.getName(), com.lionsun.entity.Cliente.class.getName(),
                com.lionsun.f2.Operacion.class.getName(), com.lionsun.f2.HistorialCambio.class.getName());
    }
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
}
