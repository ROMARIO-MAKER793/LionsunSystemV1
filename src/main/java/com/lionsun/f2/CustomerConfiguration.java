package com.lionsun.f2;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = CustomerRepository.class)
public class CustomerConfiguration {
    @Bean
    Clock applicationClock() {
        return Clock.systemUTC();
    }
}