package de.ticketdesk.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Locale;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * One PostgreSQL server per test JVM. Docker (Testcontainers) is used when a Docker daemon is
 * reachable; otherwise the same PostgreSQL binaries are started by embedded-postgres, so the suite
 * runs on a machine without Docker while CI uses the container path. Each test class gets its own
 * freshly created database, so Flyway always migrates a clean schema.
 */
public final class PostgresTestServer {

    private static final String CONTAINER_DB = "ticketdesk";
    private static boolean started;
    private static String adminUrl;
    private static String username;
    private static String password;
    private static String mode;
    private static final java.util.Map<String, String> databases = new java.util.concurrent.ConcurrentHashMap<>();

    private PostgresTestServer() {
    }

    public static synchronized void ensureStarted() {
        if (started) {
            return;
        }
        if (dockerAvailable()) {
            PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName(CONTAINER_DB)
                .withUsername("ticketdesk")
                .withPassword("ticketdesk");
            container.start();
            adminUrl = container.getJdbcUrl();
            username = container.getUsername();
            password = container.getPassword();
            mode = "testcontainers (" + container.getDockerImageName() + ")";
        } else {
            try {
                EmbeddedPostgres postgres = EmbeddedPostgres.builder().start();
                adminUrl = postgres.getJdbcUrl("postgres", "postgres");
                username = "postgres";
                password = "postgres";
                mode = "embedded-postgres (port " + postgres.getPort() + ")";
            } catch (Exception ex) {
                throw new IllegalStateException("No PostgreSQL available for the integration tests", ex);
            }
        }
        started = true;
        System.out.println("[tests] PostgreSQL backend: " + mode);
    }

    public static String username() {
        ensureStarted();
        return username;
    }

    public static String password() {
        ensureStarted();
        return password;
    }

    /**
     * Creates (or recreates) the database for one test class and returns its JDBC URL. Memoised,
     * because the Spring property supplier may be asked more than once per context.
     */
    public static synchronized String freshDatabase(String database) {
        ensureStarted();
        String name = database.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        String created = databases.get(name);
        if (created != null) {
            return created;
        }
        try (Connection connection = DriverManager.getConnection(adminUrl, username, password);
             Statement statement = connection.createStatement()) {
            statement.execute("drop database if exists " + name + " with (force)");
            statement.execute("create database " + name);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create test database " + name, ex);
        }
        String url = urlFor(name);
        databases.put(name, url);
        return url;
    }

    private static String urlFor(String database) {
        int queryStart = adminUrl.indexOf('?');
        String base = queryStart >= 0 ? adminUrl.substring(0, queryStart) : adminUrl;
        int databaseStart = base.lastIndexOf('/');
        return base.substring(0, databaseStart + 1) + database;
    }

    private static boolean dockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable ex) {
            return false;
        }
    }
}
