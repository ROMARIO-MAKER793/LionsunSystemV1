package com.lionsun.unit;

import com.lionsun.testsupport.IntegrationDatabaseAccessPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IntegrationDatabaseAccessPolicyTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "jdbc:sqlserver://localhost;databaseName=LionsunSystemV1",
            "jdbc:sqlserver://127.0.0.1:1433;databaseName=lionsun_test",
            "jdbc:sqlserver://production.invalid:1433;databaseName=lionsun",
            "jdbc:sqlserver://container.invalid:1433;databaseName=isolated_test",
            "jdbc:tc:sqlserver:2022-latest:///test",
            "jdbc:h2:mem:test"
    })
    void noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String datasourceUrl) {
        assertThrows(IllegalStateException.class,
                () -> IntegrationDatabaseAccessPolicy.requireAuthorizedTarget(datasourceUrl, null));
    }

    @Test
    void separateMigrationTargetCannotBypassTheGuardOrLeakItsUrl() {
        String migrationUrl = "jdbc:sqlserver://private.invalid;password=not-a-real-secret";

        var failure = assertThrows(IllegalStateException.class,
                () -> IntegrationDatabaseAccessPolicy.requireAuthorizedTarget(
                        "jdbc:sqlserver://localhost;databaseName=test", migrationUrl));

        assertFalse(failure.getMessage().contains(migrationUrl));
        assertFalse(failure.getMessage().contains("not-a-real-secret"));
    }

    @Test
    void sqlServerDriverIsUnavailableToTheUnitTestRuntime() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver",
                        false, getClass().getClassLoader()));
    }
}
