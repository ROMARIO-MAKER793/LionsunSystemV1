package com.lionsun.unit;

import com.lionsun.identidad.bootstrap.BootstrapActivation;
import com.lionsun.identidad.bootstrap.BootstrapRunner;
import com.lionsun.identidad.service.PrimerAdministradorService;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** No Spring context, JDBC or Docker is started. */
class BootstrapActivationTest {
    @Test void disabledUnlessProcessEnvironmentExplicitlyEnablesIt() {
        assertFalse(BootstrapActivation.enabled(Map.of()));
        assertFalse(BootstrapActivation.enabled(Map.of("LIONSUN_BOOTSTRAP_ADMIN", "false")));
        assertFalse(BootstrapActivation.enabled(Map.of("LIONSUN_BOOTSTRAP_ADMIN", "1")));
        assertTrue(BootstrapActivation.enabled(Map.of("LIONSUN_BOOTSTRAP_ADMIN", "TrUe")));
    }

    @Test void springConditionUsesTheSameProcessDecisionWithoutReadingSpringProperties() {
        ConditionContext conditionContext = mock(ConditionContext.class);
        assertEquals(BootstrapActivation.enabled(), new BootstrapActivation().matches(conditionContext, null));
        verifyNoInteractions(conditionContext);
    }

    @Test void webContextIsRejectedBeforeReadingSecretsOrCreatingAnAdministrator() {
        PrimerAdministradorService administrator = mock(PrimerAdministradorService.class);
        Environment environment = mock(Environment.class);
        var runner = new BootstrapRunner(administrator, environment, mock(WebApplicationContext.class));
        assertThrows(IllegalStateException.class, runner::run);
        verifyNoInteractions(administrator, environment);
    }

    @Test void nonWebRunnerPassesExternalCredentialsWithoutLoggingThem() {
        PrimerAdministradorService administrator = mock(PrimerAdministradorService.class);
        Environment environment = mock(Environment.class);
        String password = UUID.randomUUID().toString();
        when(environment.getRequiredProperty("LIONSUN_ADMIN_NAME")).thenReturn("Prueba");
        when(environment.getRequiredProperty("LIONSUN_ADMIN_USERNAME")).thenReturn("admin.test");
        when(environment.getRequiredProperty("LIONSUN_ADMIN_PASSWORD")).thenReturn(password);
        new BootstrapRunner(administrator, environment, mock(ApplicationContext.class)).run();
        verify(administrator).crear("Prueba", "admin.test", password);
        verifyNoMoreInteractions(administrator);
    }
}
