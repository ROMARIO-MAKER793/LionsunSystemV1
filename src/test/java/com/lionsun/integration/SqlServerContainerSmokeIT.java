package com.lionsun.integration;

import com.lionsun.testsupport.IsolatedSqlServer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Stage 1: no Spring, no Flyway and no connection settings from application.properties. */
@Tag("integration")
@Isolated("Only one SQL Server test container may run at a time")
class SqlServerContainerSmokeIT {

    @Test
    void officialDisposableSqlServerStartsAndAcceptsJdbc() throws Exception {
        try (var sql = IsolatedSqlServer.newContainer()) {
            sql.start();
            assertTrue(sql.isRunning());
            try (var connection = DriverManager.getConnection(
                    sql.getJdbcUrl(), sql.getUsername(), sql.getPassword());
                 var statement = connection.createStatement()) {
                try (var result = statement.executeQuery(
                        "SELECT CAST(SERVERPROPERTY('ProductVersion') AS varchar(32)), DB_NAME()")) {
                    assertTrue(result.next());
                    String version = result.getString(1);
                    assertTrue(version.startsWith("16."));
                    assertEquals("master", result.getString(2));
                    String memory;
                    try (var memoryStatement = connection.createStatement();
                         var usage = memoryStatement.executeQuery(
                                 "SELECT physical_memory_in_use_kb FROM sys.dm_os_process_memory")) {
                        assertTrue(usage.next());
                        memory = Long.toString(usage.getLong(1));
                    }
                    var cgroup = sql.execInContainer("sh", "-c",
                            "if [ -f /sys/fs/cgroup/memory.current ]; then "
                                    + "cat /sys/fs/cgroup/memory.current; "
                                    + "else cat /sys/fs/cgroup/memory/memory.usage_in_bytes; fi");
                    assertEquals(0, cgroup.getExitCode());
                    Files.createDirectories(Path.of("target"));
                    Files.writeString(Path.of("target/f1-stage1-report.txt"),
                            "image=" + IsolatedSqlServer.IMAGE + "\n"
                                    + "version=" + version + "\n"
                                    + "containerId=" + sql.getContainerId() + "\n"
                                    + "hostPort=" + sql.getMappedPort(1433) + "\n"
                                    + "sqlProcessMemoryKiB=" + memory + "\n"
                                    + "containerMemoryBytes=" + cgroup.getStdout().trim() + "\n"
                                    + "containerLimitBytes=" + IsolatedSqlServer.MEMORY_LIMIT_BYTES + "\n"
                                    + "jdbc=OK; spring=NOT_STARTED; migrations=NOT_RUN\n");
                }
            }
        }
    }
}
