package de.ticketdesk.common;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** Small formatting helper for the templates; every timestamp is rendered in UTC. */
@Component("fmt")
public class TimeFormat {

    private static final DateTimeFormatter TIMESTAMP =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    public String ts(Instant instant) {
        return instant == null ? "" : TIMESTAMP.format(instant) + " UTC";
    }

    public String minutes(Double minutes) {
        if (minutes == null) {
            return "n/a";
        }
        long total = Math.round(minutes);
        if (total < 60) {
            return total + " min";
        }
        long hours = total / 60;
        long rest = total % 60;
        return rest == 0 ? hours + " h" : hours + " h " + rest + " min";
    }

    /** Human label for a ticket status. */
    public String statusLabel(Object status) {
        String value = String.valueOf(status);
        return switch (value) {
            case "OPEN" -> "Open";
            case "IN_PROGRESS" -> "In progress";
            case "RESOLVED" -> "Resolved";
            case "CLOSED" -> "Closed";
            default -> value;
        };
    }

    /** Label for the button that triggers a status transition. */
    public String action(Object status) {
        String value = String.valueOf(status);
        return switch (value) {
            case "OPEN" -> "Reopen ticket";
            case "IN_PROGRESS" -> "Start work";
            case "RESOLVED" -> "Mark resolved";
            case "CLOSED" -> "Close ticket";
            default -> value;
        };
    }

    /** Human readable file size for the attachment list. */
    public String fileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0);
        }
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public String dueIn(long minutesUntilDue) {
        Duration duration = Duration.ofMinutes(Math.abs(minutesUntilDue));
        long hours = duration.toHours();
        long minutes = duration.toMinutesPart();
        String text = hours > 0 ? hours + " h " + minutes + " min" : minutes + " min";
        return minutesUntilDue >= 0 ? "in " + text : "overdue by " + text;
    }
}
