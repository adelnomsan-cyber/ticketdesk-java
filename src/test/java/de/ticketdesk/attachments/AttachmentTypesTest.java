package de.ticketdesk.attachments;

import static org.assertj.core.api.Assertions.assertThat;

import de.ticketdesk.tickets.service.AttachmentTypes;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The allowlist is decided by the bytes, not by the content type the browser claims. */
class AttachmentTypesTest {

    private static byte[] concat(byte[] head, String tail) {
        byte[] text = tail.getBytes(StandardCharsets.UTF_8);
        byte[] all = new byte[head.length + text.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(text, 0, all, head.length, text.length);
        return all;
    }

    @Test
    @DisplayName("signatures of the allowed image, PDF and ZIP formats are recognised")
    void signatures() {
        assertThat(AttachmentTypes.detect(concat(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}, "x"),
            "image/png")).isEqualTo("image/png");
        assertThat(AttachmentTypes.detect(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00}, "image/jpeg"))
            .isEqualTo("image/jpeg");
        assertThat(AttachmentTypes.detect("GIF89a-rest".getBytes(StandardCharsets.US_ASCII), "image/gif"))
            .isEqualTo("image/gif");
        assertThat(AttachmentTypes.detect("RIFF0000WEBPVP8 ".getBytes(StandardCharsets.US_ASCII), "image/webp"))
            .isEqualTo("image/webp");
        assertThat(AttachmentTypes.detect("%PDF-1.7 body".getBytes(StandardCharsets.US_ASCII), "application/pdf"))
            .isEqualTo("application/pdf");
        assertThat(AttachmentTypes.detect(new byte[] {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00}, "application/zip"))
            .isEqualTo("application/zip");
    }

    @Test
    @DisplayName("plain text and CSV are accepted, and a text file never becomes an image")
    void text() {
        assertThat(AttachmentTypes.detect("Error at 10:02\nreproduce it".getBytes(StandardCharsets.UTF_8),
            "text/plain")).isEqualTo("text/plain");
        assertThat(AttachmentTypes.detect("id,amount\n1,20".getBytes(StandardCharsets.UTF_8), "text/csv"))
            .isEqualTo("text/csv");
        assertThat(AttachmentTypes.detect("<html><script>alert(1)</script>".getBytes(StandardCharsets.UTF_8),
            "image/png")).isEqualTo("text/plain");
    }

    @Test
    @DisplayName("an executable, an empty file and a binary blob are refused")
    void refused() {
        assertThat(AttachmentTypes.detect(new byte[] {'M', 'Z', (byte) 0x90, 0x00, 0x03}, "image/png")).isNull();
        assertThat(AttachmentTypes.detect(new byte[0], "text/plain")).isNull();
        assertThat(AttachmentTypes.detect(new byte[] {0x01, 0x02, 0x03, 0x04}, "text/plain")).isNull();
    }
}
