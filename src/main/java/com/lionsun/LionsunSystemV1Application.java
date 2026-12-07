package com.lionsun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;
import com.lionsun.identidad.bootstrap.BootstrapActivation;
import com.lionsun.configuracion.ConfiguracionPersistencia;
import com.lionsun.configuracion.ConfiguracionReloj;
import com.lionsun.configuracion.ConfiguracionSeguridad;
import com.lionsun.configuracion.ConfiguracionErroresValidacion;
import com.lionsun.operaciones.service.EjecutorOperacion;
import com.lionsun.clientes.controller.ClienteController;
import com.lionsun.clientes.controller.ManejadorErroresCliente;
import com.lionsun.clientes.mapper.ClienteMapper;
import com.lionsun.clientes.service.impl.ClienteServiceImpl;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = "com.lionsun.identidad")
@Import({ConfiguracionPersistencia.class, ConfiguracionSeguridad.class, ConfiguracionErroresValidacion.class,
        com.lionsun.configuracion.ControladorFrontend.class,
        com.lionsun.configuracion.ConfiguracionBodySecret.class,
        com.lionsun.operaciones.repository.BodySecretRepository.class,
        com.lionsun.operaciones.service.impl.BodySecretServiceImpl.class,
        com.lionsun.operaciones.controller.BodySecretController.class,
        ConfiguracionReloj.class, EjecutorOperacion.class,
        com.lionsun.operaciones.controller.MovimientosGuiasClienteController.class,
        com.lionsun.operaciones.service.impl.MovimientosGuiasClienteServiceImpl.class,
        com.lionsun.operaciones.repository.MovimientosGuiasClienteRepository.class,
        com.lionsun.operaciones.controller.ReporteDeudoresController.class,
        com.lionsun.operaciones.service.impl.ReporteDeudoresServiceImpl.class,
        com.lionsun.operaciones.repository.ReporteDeudoresRepository.class,
        com.lionsun.operaciones.controller.ReporteCobranzasController.class,
        com.lionsun.operaciones.service.impl.ReporteCobranzasServiceImpl.class,
        com.lionsun.operaciones.repository.ReporteCobranzasRepository.class,
        com.lionsun.operaciones.controller.ReporteVentasController.class,
        com.lionsun.operaciones.service.impl.ReporteVentasServiceImpl.class,
        com.lionsun.operaciones.repository.ReporteVentasRepository.class,
        com.lionsun.operaciones.controller.ResumenAdministrativoController.class,
        com.lionsun.operaciones.service.impl.ResumenAdministrativoServiceImpl.class,
        ClienteController.class, ManejadorErroresCliente.class, ClienteServiceImpl.class, ClienteMapper.class,
        com.lionsun.clientes.service.impl.EstadoCuentaServiceImpl.class,
        com.lionsun.cobranzas.controller.CreditoController.class,
        com.lionsun.cobranzas.service.impl.CreditoConsultaServiceImpl.class,
        com.lionsun.cobranzas.service.impl.AplicacionCreditoServiceImpl.class,
        com.lionsun.clientes.service.impl.DeudoresConsultaServiceImpl.class,
        com.lionsun.guias.controller.GuiaController.class,
        com.lionsun.guias.controller.AnulacionGuiaController.class,
        com.lionsun.guias.service.impl.AnulacionGuiaServiceImpl.class,
        com.lionsun.guias.controller.ManejadorErroresGuia.class,
        com.lionsun.guias.service.impl.GuiaServiceImpl.class,
        com.lionsun.guias.mapper.GuiaMapper.class,
        com.lionsun.cobranzas.controller.ReversionPagoController.class, com.lionsun.cobranzas.service.impl.ReversionPagoServiceImpl.class, com.lionsun.cobranzas.controller.CobranzaController.class, com.lionsun.cobranzas.controller.ManejadorErroresCobranza.class, com.lionsun.cobranzas.service.impl.PagoServiceImpl.class, com.lionsun.cobranzas.service.impl.CobranzaConsultaServiceImpl.class})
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
