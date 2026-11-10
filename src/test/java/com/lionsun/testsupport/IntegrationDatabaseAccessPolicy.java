package com.lionsun.testsupport;

import java.util.Set;

/** Pure, fail-closed policy. F0 has no authorized integration database targets. */
public final class IntegrationDatabaseAccessPolicy {

    // F1 must supply a trusted isolated target before integration can be enabled.
    // No environment variable, profile, or request can populate this F0 registry.
    private static final Set<String> AUTHORIZED_JDBC_TARGETS = Set.of();

    private IntegrationDatabaseAccessPolicy() {
    }

    public static void requireAuthorizedTarget(String datasourceUrl, String migrationUrl) {
        if (datasourceUrl == null || datasourceUrl.isBlank()) {
            throw new IllegalStateException(
                    "Integración bloqueada: falta un destino JDBC aislado autorizado.");
        }

        if (!AUTHORIZED_JDBC_TARGETS.contains(datasourceUrl)
                || (migrationUrl != null && !migrationUrl.isBlank()
                && !AUTHORIZED_JDBC_TARGETS.contains(migrationUrl))) {
            throw new IllegalStateException(
                    "Integración bloqueada: F0 no tiene destinos JDBC autorizados; requiere preparar F1.");
        }
    }
}
