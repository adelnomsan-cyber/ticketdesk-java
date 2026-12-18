package de.ticketdesk.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.ticketdesk.support.AbstractIntegrationTest;
import de.ticketdesk.users.service.UserService;
import de.ticketdesk.support.TestDatabase;
import de.ticketdesk.tickets.domain.CommentVisibility;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** TD-A1: Requester A cannot read requester B ticket or internal notes via direct URL. */
class AcceptanceA1AuthorizationTest extends AbstractIntegrationTest {

    @Autowired
    private UserService userService;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, AcceptanceA1AuthorizationTest.class);
    }

    @Test
    @DisplayName("TD-A1 foreign tickets answer 404 and internal notes never reach the requester")
    void requesterIsolation() throws Exception {
        Ticket own = createTicket("requester1@ticketdesk.local", Priority.P3, "Keyboard of my laptop is broken");
        Ticket foreign = createTicket("requester2@ticketdesk.local", Priority.P3, "Mona private salary question");

        ticketService.addComment(own.getId(), principal("agent1@ticketdesk.local"),
            "INTERNAL-MARKER-ONLY-AGENTS", CommentVisibility.INTERNAL);
        ticketService.addComment(own.getId(), principal("agent1@ticketdesk.local"),
            "Public progress update for the requester", CommentVisibility.PUBLIC);

        MockHttpSession requester = login("requester1@ticketdesk.local");

        String ownPage = mockMvc.perform(get("/tickets/" + own.getId()).session(requester))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        assertThat(ownPage).contains("Public progress update for the requester");
        assertThat(ownPage).doesNotContain("INTERNAL-MARKER-ONLY-AGENTS");

        mockMvc.perform(get("/tickets/" + foreign.getId()).session(requester))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/tickets/" + foreign.getId() + "/comments").session(requester).with(csrf())
                .param("body", "trying to write on a foreign ticket"))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/tickets").session(requester))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString(own.getRef())))
            .andExpect(content().string(not(containsString(foreign.getRef()))));
    }

    @Test
    @DisplayName("TD-A1 an agent without the team membership also gets 404, not a permission hint")
    void agentOutsideTeamSeesNothing() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P4, "Monitor request for the desk");
        if (userRepository.findByEmail("outsider@ticketdesk.local").isEmpty()) {
            userService.create(principal("admin@ticketdesk.local"), "outsider@ticketdesk.local", "Outsider Agent",
                de.ticketdesk.users.domain.Role.AGENT, DEMO_PASSWORD);
        }

        MockHttpSession agent = login("outsider@ticketdesk.local");
        mockMvc.perform(get("/tickets/" + ticket.getId()).session(agent))
            .andExpect(status().isNotFound());
    }
}
