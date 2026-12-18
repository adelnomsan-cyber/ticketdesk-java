package de.ticketdesk.common;

/** Server-side validation failure that is not covered by bean validation annotations. */
public class InvalidInputException extends RuntimeException {

    public InvalidInputException(String message) {
        super(message);
    }
}
