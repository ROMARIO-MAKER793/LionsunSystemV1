package com.lionsun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;
import com.lionsun.f1.BootstrapActivation;

@SpringBootApplication(scanBasePackages = {"com.lionsun.f1", "com.lionsun.f2"})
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
