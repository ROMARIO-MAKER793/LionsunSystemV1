package com.lionsun.integration;

import com.lionsun.testsupport.IntegrationDatabaseInitializer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

@Tag("integration")
@SpringBootTest
@ContextConfiguration(initializers = IntegrationDatabaseInitializer.class)
class LionsunSystemV1ApplicationIT {

	@Test
	void contextLoads() {
	}

}
