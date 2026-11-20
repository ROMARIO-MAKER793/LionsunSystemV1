package com.lionsun.configuracion;

import com.lionsun.clientes.entity.Cliente;
import com.lionsun.identidad.entity.Usuario;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.auditoria.entity.HistorialCambio;
import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.repository.OperacionRepository;
import com.lionsun.identidad.repository.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

/** Selección explícita del modelo habilitado; las finanzas antiguas siguen inactivas. */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = {UsuarioRepository.class, ClienteRepository.class,
        OperacionRepository.class, HistorialCambioRepository.class,
        com.lionsun.guias.repository.VentaRepository.class, com.lionsun.guias.repository.AjusteRepository.class, com.lionsun.cobranzas.repository.CobranzaRepository.class},
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = {
                "com\\.lionsun\\.identidad\\.repository\\.(?!UsuarioRepository$).*",
                "com\\.lionsun\\.clientes\\.repository\\.(?!ClienteRepository$).*",
                "com\\.lionsun\\.operaciones\\.repository\\.(?!(OperacionRepository|ResumenAdministrativoRepository)$).*",
                "com\\.lionsun\\.auditoria\\.repository\\.(?!HistorialCambioRepository$).*"
        }))
public class ConfiguracionPersistencia {
    @Bean
    PersistenceManagedTypes persistenceManagedTypes() {
        return PersistenceManagedTypes.of(Usuario.class.getName(), Cliente.class.getName(),
                Operacion.class.getName(), HistorialCambio.class.getName(),
                com.lionsun.guias.entity.Venta.class.getName(), com.lionsun.guias.entity.Ajuste.class.getName(), com.lionsun.cobranzas.entity.Cobranza.class.getName(), com.lionsun.cobranzas.entity.Pago.class.getName(), com.lionsun.cobranzas.entity.AplicacionPago.class.getName(), com.lionsun.cobranzas.entity.ReversionPago.class.getName(), com.lionsun.cobranzas.entity.CompensacionAplicacion.class.getName());
    }
}
