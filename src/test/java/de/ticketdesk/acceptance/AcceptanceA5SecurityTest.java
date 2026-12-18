package de.ticketdesk.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.ticketdesk.support.AbstractIntegrationTest;
import de.ticketdesk.support.TestDatabase;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.users.domain.User;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** TD-A5: missing or invalid CSRF token on a mutation is rejected; a disabled account cannot access. */
class AcceptanceA5SecurityTest extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, AcceptanceA5SecurityTest.class);
    }

    @Test
    @DisplayName("TD-A5 a POST without a CSRF token is rejected with 403 and creates nothing")
    void missingCsrfTokenIsRejected() throws Exception {
        MockHttpSession requester = login("requester1@ticketdesk.local");
        long ticketsBefore = ticketRepository.count();

        mockMvc.perform(post("/tickets").session(requester)
                .param("title", "Forged request without token")
                .param("description", "This request has no CSRF token and must not be accepted.")
                .param("categoryId", category("Hardware").getId().toString())
                .param("priority", "P3"))
            .andExpect(status().isForbidden());

        assertThat(ticketRepository.count()).isEqualTo(ticketsBefore);
    }

    @Test
    @DisplayName("TD-A5 an anonymous visitor is redirected to the login page")
    void anonymousIsRedirected() throws Exception {
        mockMvc.perform(get("/tickets")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    @DisplayName("TD-A5 a disabled account cannot sign in and an open session stops working")
    void disabledAccountLosesAccess() throws Exception {
        User requester = user("requester1@ticketdesk.local");
        MockHttpSession session = login("requester1@ticketdesk.local");
        mockMvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());

        disableAccount(requester.getId());

        mockMvc.perform(get("/dashboard").session(session))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?disabled"));

        mockMvc.perform(formLogin("/login").user("requester1@ticketdesk.local").password(DEMO_PASSWORD))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?error"));

        enableAccount(requester.getId());
    }

    @Test
    @DisplayName("TD-A5 a requester cannot reach administration endpoints")
    void requesterCannotReachAdmin() throws Exception {
        MockHttpSession requester = login("requester1@ticketdesk.local");
        mockMvc.perform(get("/admin/reports").session(requester)).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/audit").session(requester)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TD-A5 internal notes are rejected for requesters even when the field is forged")
    void requesterCannotCreateInternalNote() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P4, "Headset replacement needed");
        MockHttpSession requester = login("requester1@ticketdesk.local");

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments").session(requester).with(csrf())
                .param("body", "Trying to hide a note from myself")
                .param("visibility", "INTERNAL"))
            .andExpect(status().is3xxRedirection());

        assertThat(commentRepository.findByTicketIdOrderByCreatedAtAsc(ticket.getId()))
            .singleElement()
            .satisfies(comment -> assertThat(comment.getVisibility().name()).isEqualTo("PUBLIC"));
    }

    private void disableAccount(UUID userId) throws Exception {
        MockHttpSession admin = login("admin@ticketdesk.local");
        mockMvc.perform(post("/admin/users/" + userId + "/status").session(admin).with(csrf())
                .param("active", "false"))
            .andExpect(status().is3xxRedirection());
    }

    private void enableAccount(UUID userId) throws Exception {
        MockHttpSession admin = login("admin@ticketdesk.local");
        mockMvc.perform(post("/admin/users/" + userId + "/status").session(admin).with(csrf())
                .param("active", "true"))
            .andExpect(status().is3xxRedirection());
    }
}
