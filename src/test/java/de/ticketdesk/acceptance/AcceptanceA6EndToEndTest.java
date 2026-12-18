package de.ticketdesk.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.demo.DemoDataSeeder;
import de.ticketdesk.support.AbstractIntegrationTest;
import de.ticketdesk.support.TestDatabase;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** TD-A6: clean DB migration + seed + login + ticket resolution succeeds. */
class AcceptanceA6EndToEndTest extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, AcceptanceA6EndToEndTest.class);
    }

    @Autowired
    private Flyway flyway;

    @Autowired
    private DemoDataSeeder demoDataSeeder;

    @Test
    @DisplayName("TD-A6 the migrations run on an empty database and seed the demo accounts")
    void migrationsAndSeedAccounts() {
        assertThat(flyway.info().applied()).hasSize(2);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("2");
        assertThat(userRepository.count()).isGreaterThanOrEqualTo(6);
        assertThat(userRepository.findByEmail("admin@ticketdesk.local")).isPresent();
        assertThat(userRepository.findByEmail("agent1@ticketdesk.local")).isPresent();
        assertThat(userRepository.findByEmail("requester1@ticketdesk.local")).isPresent();
        assertThat(categoryRepository.count()).isEqualTo(5);
        assertThat(jdbc.queryForObject("select count(*) from teams", Integer.class)).isEqualTo(2);
    }

    @Test
    @DisplayName("TD-A6 the demo seeder creates tickets with comments and audit entries")
    void demoSeedCreatesTickets() {
        demoDataSeeder.run(new DefaultApplicationArguments(new String[0]));
        assertThat(ticketRepository.count()).isGreaterThanOrEqualTo(7);
        assertThat(commentRepository.count()).isGreaterThanOrEqualTo(3);
        assertThat(auditEventRepository.count()).isGreaterThanOrEqualTo(10);
    }

    @Test
    @DisplayName("TD-A6 requester creates a ticket, agent claims and resolves it, requester sees the resolution")
    void createClaimResolve() throws Exception {
        MockHttpSession requester = login("requester1@ticketdesk.local");
        MvcResult created = mockMvc.perform(post("/tickets").session(requester).with(csrf())
                .param("title", "Laptop does not boot after the update")
                .param("description", "The laptop restarts after the vendor logo. I cannot reach my files.")
                .param("categoryId", category("Hardware").getId().toString())
                .param("priority", "P1"))
            .andExpect(status().is3xxRedirection())
            .andReturn();
        String location = created.getResponse().getRedirectedUrl();
        assertThat(location).startsWith("/tickets/");
        UUID ticketId = UUID.fromString(location.substring("/tickets/".length()));

        MockHttpSession agent = login("agent1@ticketdesk.local");
        mockMvc.perform(post("/tickets/" + ticketId + "/claim").session(agent).with(csrf()))
            .andExpect(status().is3xxRedirection());

        long version = ticketRepository.findDetailedById(ticketId).orElseThrow().getVersion();
        mockMvc.perform(post("/tickets/" + ticketId + "/transition").session(agent).with(csrf())
                .param("status", "RESOLVED")
                .param("version", String.valueOf(version)))
            .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/tickets/" + ticketId + "/comments").session(agent).with(csrf())
                .param("body", "Replaced the power supply, the laptop boots again.")
                .param("visibility", "PUBLIC"))
            .andExpect(status().is3xxRedirection());

        String requesterView = mockMvc.perform(get("/tickets/" + ticketId).session(requester))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        assertThat(requesterView).contains("Resolved");
        assertThat(requesterView).contains("Replaced the power supply");

        Ticket stored = ticketRepository.findDetailedById(ticketId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(TicketStatus.RESOLVED);
        assertThat(stored.getResolvedAt()).isNotNull();
        assertThat(auditEventRepository.countByActionAndTicketId(AuditAction.TICKET_CREATED, ticketId)).isEqualTo(1);
        assertThat(auditEventRepository.countByActionAndTicketId(AuditAction.TICKET_CLAIMED, ticketId)).isEqualTo(1);
        assertThat(auditEventRepository.countByActionAndTicketId(AuditAction.TICKET_STATUS_CHANGED, ticketId))
            .isEqualTo(1);

        MockHttpSession admin = login("admin@ticketdesk.local");
        mockMvc.perform(get("/admin/reports").session(admin)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/reports/export.csv").session(admin))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.startsWith("priority,label,sla_hours")));
        mockMvc.perform(get("/admin/audit").session(admin)).andExpect(status().isOk());
    }
}
