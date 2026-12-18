package de.ticketdesk.common;

/** State conflict: concurrent claim, stale version, rejected transition. */
public class ConflictException extends RuntimeException {

    private final String reason;

    public ConflictException(String reason, String message) {
        super(message);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
