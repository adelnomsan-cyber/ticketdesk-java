package de.ticketdesk.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.support.AbstractIntegrationTest;
import de.ticketdesk.support.TestDatabase;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** TD-A3: invalid status transition or stale version is rejected; no partial audit entry. */
class AcceptanceA3TransitionRulesTest extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, AcceptanceA3TransitionRulesTest.class);
    }

    @Test
    @DisplayName("TD-A3 OPEN -> CLOSED is rejected and writes no audit entry")
    void invalidTransitionLeavesNoAuditTrail() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P3, "Shared drive access denied");
        MockHttpSession agent = login("agent1@ticketdesk.local");
        long auditBefore = auditEventRepository.count();

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/transition").session(agent).with(csrf())
                .param("status", "CLOSED")
                .param("version", String.valueOf(ticket.getVersion())))
            .andExpect(status().isConflict());

        assertThat(auditEventRepository.count()).isEqualTo(auditBefore);
        assertThat(auditEventRepository.countByActionAndTicketId(AuditAction.TICKET_STATUS_CHANGED, ticket.getId()))
            .isZero();
        assertThat(ticketRepository.findDetailedById(ticket.getId()).orElseThrow().getStatus())
            .isEqualTo(TicketStatus.OPEN);
    }

    @Test
    @DisplayName("TD-A3 a stale version is rejected and does not change state or audit")
    void staleVersionIsRejected() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P2, "Second monitor for the desk");
        MockHttpSession agent = login("agent1@ticketdesk.local");

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/transition").session(agent).with(csrf())
                .param("status", "IN_PROGRESS")
                .param("version", String.valueOf(ticket.getVersion())))
            .andExpect(status().is3xxRedirection());

        Ticket claimed = ticketRepository.findDetailedById(ticket.getId()).orElseThrow();
        assertThat(claimed.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        long currentVersion = claimed.getVersion();
        long auditBefore = auditEventRepository.count();

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/transition").session(agent).with(csrf())
                .param("status", "RESOLVED")
                .param("version", String.valueOf(currentVersion - 1)))
            .andExpect(status().isConflict());

        assertThat(auditEventRepository.count()).isEqualTo(auditBefore);
        Ticket unchanged = ticketRepository.findDetailedById(ticket.getId()).orElseThrow();
        assertThat(unchanged.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(unchanged.getVersion()).isEqualTo(currentVersion);
    }

    @Test
    @DisplayName("TD-A3 a requester cannot resolve a ticket through the transition endpoint")
    void requesterCannotResolve() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P1, "Laptop does not boot");
        ticketService.claim(ticket.getId(), principal("agent1@ticketdesk.local"));
        long version = ticketRepository.findDetailedById(ticket.getId()).orElseThrow().getVersion();

        MockHttpSession requester = login("requester1@ticketdesk.local");
        mockMvc.perform(post("/tickets/" + ticket.getId() + "/transition").session(requester).with(csrf())
                .param("status", "RESOLVED")
                .param("version", String.valueOf(version)))
            .andExpect(status().isConflict());

        assertThat(ticketRepository.findDetailedById(ticket.getId()).orElseThrow().getStatus())
            .isEqualTo(TicketStatus.IN_PROGRESS);
    }
}
