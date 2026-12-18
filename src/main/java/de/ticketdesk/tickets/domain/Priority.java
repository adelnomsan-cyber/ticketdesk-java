package de.ticketdesk.tickets.domain;

import java.time.Duration;

/** Priority with the calendar-hour SLA budget from the specification. */
public enum Priority {
    P1(Duration.ofHours(4), "Critical"),
    P2(Duration.ofHours(24), "High"),
    P3(Duration.ofHours(72), "Normal"),
    P4(Duration.ofHours(168), "Low");

    private final Duration sla;
    private final String label;

    Priority(Duration sla, String label) {
        this.sla = sla;
        this.label = label;
    }

    public Duration sla() {
        return sla;
    }

    public String label() {
        return label;
    }
}
