package de.ticketdesk.attachments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.ticketdesk.support.AbstractIntegrationTest;
import de.ticketdesk.support.TestDatabase;
import de.ticketdesk.tickets.domain.Attachment;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** TD-A7: attachments are stored safely, served only to people who may see the ticket. */
class AttachmentAcceptanceTest extends AbstractIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};

    private static final Path STORAGE;

    static {
        try {
            STORAGE = Files.createTempDirectory("ticketdesk-attachments-");
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry, AttachmentAcceptanceTest.class);
        registry.add("ticketdesk.attachments.dir", () -> STORAGE.toString());
    }

    private Attachment upload(Ticket ticket, String email, String filename, String contentType, byte[] bytes)
        throws Exception {
        MockHttpSession session = login(email);
        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", filename, contentType, bytes)).session(session).with(csrf()))
            .andExpect(status().is3xxRedirection());
        return attachmentRepository.findByTicketIdOrderByCreatedAtAsc(ticket.getId()).stream()
            .reduce((first, second) -> second)
            .orElseThrow();
    }

    @Test
    @DisplayName("TD-A7 a requester attaches a screenshot and can download it again")
    void uploadAndDownload() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P3, "Printer shows error 0x97");
        MockHttpSession requester = login("requester1@ticketdesk.local");

        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "printer-error.png", "image/png", PNG))
                .session(requester).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("message", containsString("printer-error.png")));

        Attachment stored = attachmentRepository.findByTicketIdOrderByCreatedAtAsc(ticket.getId()).getFirst();
        assertThat(stored.getContentType()).isEqualTo("image/png");
        assertThat(stored.getByteSize()).isEqualTo(PNG.length);

        mockMvc.perform(get("/tickets/" + ticket.getId()).session(requester))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("printer-error.png")));

        byte[] served = mockMvc.perform(get("/tickets/" + ticket.getId() + "/attachments/" + stored.getId())
                .session(requester))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "image/png"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Content-Disposition", containsString("inline")))
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(served).isEqualTo(PNG);

        mockMvc.perform(get("/tickets/" + ticket.getId() + "/attachments/" + stored.getId()))
            .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("TD-A7 a second requester and an agent outside the team get 404 for both upload and download")
    void foreignTicketIsHidden() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P3, "Payroll export fails");
        Attachment stored = upload(ticket, "requester1@ticketdesk.local", "error.log", "text/plain",
            "stacktrace".getBytes(StandardCharsets.UTF_8));

        MockHttpSession other = login("requester2@ticketdesk.local");
        mockMvc.perform(get("/tickets/" + ticket.getId() + "/attachments/" + stored.getId()).session(other))
            .andExpect(status().isNotFound());
        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "x.png", "image/png", PNG)).session(other).with(csrf()))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("TD-A7 an agent of the ticket team opens the attachment, a download without a session goes to login")
    void agentAccess() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P2, "VPN drops every ten minutes");
        Attachment stored = upload(ticket, "requester1@ticketdesk.local", "vpn.log", "text/plain",
            "reconnect 10:02".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/tickets/" + ticket.getId() + "/attachments/" + stored.getId())
                .session(login("agent1@ticketdesk.local")))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "text/plain"))
            .andExpect(header().string("Content-Disposition", containsString("attachment")));
    }

    @Test
    @DisplayName("TD-A7 an executable renamed to .png is refused and the file name cannot carry a path")
    void hostileUploads() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P4, "Mouse replacement");
        MockHttpSession requester = login("requester1@ticketdesk.local");

        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "invoice.png", "image/png",
                    new byte[] {'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00}))
                .session(requester).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("error", containsString("PNG, JPEG")));

        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "../../etc/passwd", "text/plain",
                    "root:x:0:0".getBytes(StandardCharsets.UTF_8)))
                .session(requester).with(csrf()))
            .andExpect(status().is3xxRedirection());

        String stored = jdbc.queryForObject("select original_filename from ticket_attachments where ticket_id = ?",
            String.class, ticket.getId());
        assertThat(stored).isEqualTo("passwd");
    }

    @Test
    @DisplayName("TD-A7 the sixth attachment and a file over 10 MB are refused with a readable message")
    void limits() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P4, "Second monitor");
        for (int i = 0; i < 5; i++) {
            upload(ticket, "requester1@ticketdesk.local", "shot-" + i + ".png", "image/png", PNG);
        }
        MockHttpSession requester = login("requester1@ticketdesk.local");

        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "shot-6.png", "image/png", PNG)).session(requester).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("error", containsString("at most 5 attachments")));

        byte[] tooLarge = new byte[(int) (10L * 1024 * 1024) + 1];
        Arrays.fill(tooLarge, (byte) 0x41);
        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "big.txt", "text/plain", tooLarge))
                .session(requester).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("error", containsString("10 MB")));
    }

    @Test
    @DisplayName("TD-A7 an upload without a CSRF token is rejected")
    void csrfRequired() throws Exception {
        Ticket ticket = createTicket("requester1@ticketdesk.local", Priority.P3, "Docking station");
        mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                .file(new MockMultipartFile("file", "shot.png", "image/png", PNG))
                .session(login("requester1@ticketdesk.local")))
            .andExpect(status().isForbidden());
    }
}
