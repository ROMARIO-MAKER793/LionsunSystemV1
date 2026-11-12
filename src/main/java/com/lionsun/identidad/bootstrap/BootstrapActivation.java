package com.lionsun.identidad.bootstrap;

import java.util.Map;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.web.context.WebApplicationContext;

/** Bootstrap is enabled only by the process environment, never Spring properties or CLI arguments. */
public final class BootstrapActivation implements Condition {
    public static boolean enabled() { return enabled(System.getenv()); }

    public static boolean enabled(Map<String, String> processEnvironment) {
        return "true".equalsIgnoreCase(processEnvironment.get("LIONSUN_BOOTSTRAP_ADMIN"));
    }

    public static void requireNonWeb(ApplicationContext context) {
        if (context instanceof WebApplicationContext)
            throw new IllegalStateException("Bootstrap requires a non-web application context");
    }

    @Override public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        return enabled();
    }
}
