package de.ticketdesk.support;

import org.springframework.test.context.DynamicPropertyRegistry;

/** Registers a fresh PostgreSQL database for the given test class. */
public final class TestDatabase {

    private TestDatabase() {
    }

    public static void register(DynamicPropertyRegistry registry, Class<?> testClass) {
        String database = "td_" + testClass.getSimpleName();
        registry.add("spring.datasource.url", () -> PostgresTestServer.freshDatabase(database));
        registry.add("spring.datasource.username", PostgresTestServer::username);
        registry.add("spring.datasource.password", PostgresTestServer::password);
        registry.add("ticketdesk.demo.enabled", () -> "true");
        registry.add("ticketdesk.demo.password", () -> "TicketDesk#2026");
    }
}
