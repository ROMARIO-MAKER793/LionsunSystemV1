package com.lionsun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;
import com.lionsun.f1.BootstrapActivation;
import com.lionsun.configuracion.ConfiguracionPersistencia;
import com.lionsun.configuracion.ConfiguracionReloj;
import com.lionsun.configuracion.ConfiguracionSeguridad;
import com.lionsun.mapper.UsuarioMapper;
import com.lionsun.operaciones.service.EjecutorOperacion;
import com.lionsun.clientes.controller.ClienteController;
import com.lionsun.clientes.controller.ManejadorErroresCliente;
import com.lionsun.clientes.mapper.ClienteMapper;
import com.lionsun.clientes.service.impl.ClienteServiceImpl;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = "com.lionsun.f1")
@Import({ConfiguracionPersistencia.class, ConfiguracionSeguridad.class,
        ConfiguracionReloj.class, UsuarioMapper.class, EjecutorOperacion.class,
        ClienteController.class, ManejadorErroresCliente.class, ClienteServiceImpl.class, ClienteMapper.class})
public class LionsunSystemV1Application {

	public static void main(String[] args) {
		SpringApplication application = new SpringApplication(LionsunSystemV1Application.class);
		if (BootstrapActivation.enabled()) {
			application.setWebApplicationType(WebApplicationType.NONE);
			// Reject external overrides before refresh, JDBC setup or starting a web server.
			application.addInitializers(BootstrapActivation::requireNonWeb);
			try (var context = application.run(args)) {
				// Bootstrap is a one-shot, non-web operation.
			}
		} else {
			application.run(args);
		}
	}

}
