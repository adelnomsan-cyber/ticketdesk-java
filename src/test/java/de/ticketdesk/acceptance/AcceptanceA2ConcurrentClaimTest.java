package de.ticketdesk.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.common.ConflictException;
import de.ticketdesk.support.AbstractIntegrationTest;
import de.ticketdesk.support.TestDatabase;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** TD-A2: two agents claim the same ticket concurrently; exactly one succeeds. */
class AcceptanceA2ConcurrentClaimTest extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, AcceptanceA2ConcurrentClaimTest.class);
    }

    @Test
    @DisplayName("TD-A2 exactly one of two simultaneous claims wins and one audit entry is written")
    void concurrentClaims() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P2, "VPN drops every ten minutes");
        CyclicBarrier startTogether = new CyclicBarrier(2);

        Callable<Boolean> agent1Claim = () -> {
            startTogether.await(10, TimeUnit.SECONDS);
            try {
                ticketService.claim(ticket.getId(), principal("agent1@ticketdesk.local"));
                return true;
            } catch (ConflictException ex) {
                return false;
            }
        };
        Callable<Boolean> agent2Claim = () -> {
            startTogether.await(10, TimeUnit.SECONDS);
            try {
                ticketService.claim(ticket.getId(), principal("agent2@ticketdesk.local"));
                return true;
            } catch (ConflictException ex) {
                return false;
            }
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(agent1Claim);
            Future<Boolean> second = pool.submit(agent2Claim);
            List<Boolean> results = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
            assertThat(results).as("exactly one claim succeeds").containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }

        Ticket reloaded = ticketRepository.findDetailedById(ticket.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(reloaded.getAssignedTo()).isNotNull();
        assertThat(reloaded.getAssignedTo().getEmail()).isIn("agent1@ticketdesk.local", "agent2@ticketdesk.local");
        assertThat(reloaded.getVersion()).isEqualTo(1L);
        assertThat(auditEventRepository.countByActionAndTicketId(AuditAction.TICKET_CLAIMED, ticket.getId()))
            .isEqualTo(1);
    }

    @Test
    @DisplayName("TD-A2 a second claim through the web UI answers 409 and does not reassign")
    void secondClaimThroughHttp() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P3, "Printer jams on every job");

        MockHttpSession firstAgent = login("agent1@ticketdesk.local");
        mockMvc.perform(post("/tickets/" + ticket.getId() + "/claim").session(firstAgent).with(csrf()))
            .andExpect(status().is3xxRedirection());

        MockHttpSession secondAgent = login("agent2@ticketdesk.local");
        mockMvc.perform(post("/tickets/" + ticket.getId() + "/claim").session(secondAgent).with(csrf()))
            .andExpect(status().isConflict());

        Ticket reloaded = ticketRepository.findDetailedById(ticket.getId()).orElseThrow();
        assertThat(reloaded.getAssignedTo().getEmail()).isEqualTo("agent1@ticketdesk.local");
        assertThat(auditEventRepository.countByActionAndTicketId(AuditAction.TICKET_CLAIMED, ticket.getId()))
            .isEqualTo(1);
    }
}
