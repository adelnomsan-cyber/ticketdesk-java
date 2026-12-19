package de.ticketdesk.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;

import de.ticketdesk.audit.persistence.AuditEventRepository;
import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.tickets.domain.Category;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.persistence.AttachmentRepository;
import de.ticketdesk.tickets.persistence.CategoryRepository;
import de.ticketdesk.tickets.persistence.CommentRepository;
import de.ticketdesk.tickets.persistence.TicketRepository;
import de.ticketdesk.tickets.service.TicketCreateCommand;
import de.ticketdesk.tickets.service.TicketService;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base class for the integration tests: real Spring context, real PostgreSQL, real Spring Security
 * login through MockMvc. Every subclass registers its own database through {@link TestDatabase}.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    protected static final String DEMO_PASSWORD = "TicketDesk#2026";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected TicketRepository ticketRepository;

    @Autowired
    protected CommentRepository commentRepository;

    @Autowired
    protected AttachmentRepository attachmentRepository;

    @Autowired
    protected AuditEventRepository auditEventRepository;

    @Autowired
    protected CategoryRepository categoryRepository;

    @Autowired
    protected TicketService ticketService;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @BeforeEach
    protected void cleanTicketData() {
        jdbc.execute("delete from ticket_attachments");
        jdbc.execute("delete from comments");
        jdbc.execute("delete from audit_events");
        jdbc.execute("delete from tickets");
    }

    protected MockHttpSession login(String email) throws Exception {
        MockHttpSession session = (MockHttpSession) mockMvc.perform(formLogin("/login").user(email)
                .password(DEMO_PASSWORD))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                .is3xxRedirection())
            .andReturn().getRequest().getSession(false);
        assertThat(session).as("session for %s", email).isNotNull();
        return session;
    }

    protected User user(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new AssertionError("missing user " + email));
    }

    protected AppUserDetails principal(String email) {
        return new AppUserDetails(user(email));
    }

    protected Category category(String name) {
        return categoryRepository.findAllByOrderByNameAsc().stream()
            .filter(c -> c.getName().equals(name))
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing category " + name));
    }

    protected Ticket createTicket(String requesterEmail, Priority priority, String title) {
        return ticketService.create(principal(requesterEmail),
            new TicketCreateCommand(title, "Synthetic description for the acceptance test.",
                category("Hardware").getId(), priority));
    }
}
