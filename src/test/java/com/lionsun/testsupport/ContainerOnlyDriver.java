package com.lionsun.testsupport;

import com.microsoft.sqlserver.jdbc.SQLServerDriver;
import java.sql.*;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import org.testcontainers.mssqlserver.MSSQLServerContainer;

/** Test-only capability. Arbitrary URLs, even localhost URLs, cannot pass this driver. */
public final class ContainerOnlyDriver implements Driver {
    private record Target(MSSQLServerContainer owner, String actualUrl) { }
    private static final ConcurrentHashMap<String, Target> TARGETS = new ConcurrentHashMap<>();
    public static final AtomicInteger CONNECTIONS = new AtomicInteger();
    static {
        try { DriverManager.registerDriver(new ContainerOnlyDriver()); }
        catch (SQLException error) { throw new ExceptionInInitializerError(error); }
    }
    public static String authorize(MSSQLServerContainer owner, String database) {
        if (!owner.isRunning() || !database.matches("lionsun_f1_[a-f0-9]{32}"))
            throw new IllegalArgumentException("A running owned container and temporary database are required");
        String capability = "jdbc:lionsun-test:" + UUID.randomUUID();
        TARGETS.put(capability, new Target(owner, owner.getJdbcUrl() + ";databaseName=" + database));
        return capability;
    }
    public static void revoke(String capability) { TARGETS.remove(capability); }
    @Override public Connection connect(String url, Properties properties) throws SQLException {
        Target target = TARGETS.get(url);
        if (target == null || !target.owner().isRunning())
            throw new SQLException("Rejected: destination is not an authorized live test container");
        CONNECTIONS.incrementAndGet();
        return new SQLServerDriver().connect(target.actualUrl(), properties);
    }
    @Override public boolean acceptsURL(String url) { return TARGETS.containsKey(url); }
    @Override public DriverPropertyInfo[] getPropertyInfo(String url, Properties properties) {
        return new DriverPropertyInfo[0];
    }
    @Override public int getMajorVersion() { return 1; }
    @Override public int getMinorVersion() { return 0; }
    @Override public boolean jdbcCompliant() { return false; }
    @Override public Logger getParentLogger() { return Logger.getLogger("com.lionsun.testsupport"); }
}
