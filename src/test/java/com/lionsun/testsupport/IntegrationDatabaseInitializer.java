package com.lionsun.testsupport;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.Ordered;

/** Rejects an unauthorized integration context before bean refresh and JDBC setup. */
public final class IntegrationDatabaseInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext>, Ordered {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        var environment = applicationContext.getEnvironment();
        IntegrationDatabaseAccessPolicy.requireAuthorizedTarget(
                environment.getProperty("spring.datasource.url"),
                environment.getProperty("spring.flyway.url"));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
