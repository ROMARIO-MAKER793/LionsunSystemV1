package com.lionsun.identidad.bootstrap;

import org.springframework.boot.CommandLineRunner;
import com.lionsun.identidad.service.PrimerAdministradorService;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Conditional(BootstrapActivation.class)
public class BootstrapRunner implements CommandLineRunner {
    private final PrimerAdministradorService bootstrap;
    private final Environment environment;
    private final ApplicationContext context;
    public BootstrapRunner(PrimerAdministradorService bootstrap, Environment environment, ApplicationContext context) {
        this.bootstrap = bootstrap; this.environment = environment; this.context = context;
    }
    @Override public void run(String... args) {
        BootstrapActivation.requireNonWeb(context);
        bootstrap.crear(environment.getRequiredProperty("LIONSUN_ADMIN_NAME"),
                environment.getRequiredProperty("LIONSUN_ADMIN_USERNAME"),
                environment.getRequiredProperty("LIONSUN_ADMIN_PASSWORD"));
    }
}
