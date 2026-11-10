package com.lionsun.testsupport;

import java.time.Duration;
import java.util.UUID;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import org.testcontainers.mssqlserver.MSSQLServerContainer;

/** Owns only disposable containers, never an externally supplied JDBC destination. */
public final class IsolatedSqlServer {

    public static final String IMAGE = "mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04";
    public static final long MEMORY_LIMIT_BYTES = 3L * 1024 * 1024 * 1024;

    private IsolatedSqlServer() {
    }

    public static MSSQLServerContainer newContainer() {
        return new MSSQLServerContainer(IMAGE)
                .acceptLicense()
                .withPassword("Ls!" + UUID.randomUUID() + "a9")
                .withEnv("MSSQL_PID", "Developer")
                .withEnv("MSSQL_MEMORY_LIMIT_MB", "2048")
                .withUrlParam("encrypt", "true")
                .withUrlParam("trustServerCertificate", "true")
                .withLabel("com.lionsun.purpose", "f1-integration")
                .withReuse(false)
                .withStartupAttempts(1)
                .withStartupTimeout(Duration.ofMinutes(3))
                .withCreateContainerCmdModifier(command -> command.getHostConfig()
                        .withMemory(MEMORY_LIMIT_BYTES)
                        .withMemorySwap(MEMORY_LIMIT_BYTES)
                        .withNanoCPUs(2_000_000_000L)
                        .withPortBindings(new PortBinding(
                                Ports.Binding.bindIp("127.0.0.1"), ExposedPort.tcp(1433))));
    }
}
