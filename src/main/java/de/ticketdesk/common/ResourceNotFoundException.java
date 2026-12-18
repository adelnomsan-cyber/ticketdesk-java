package de.ticketdesk.common;

/** Used for "hidden" resources: authorization failures on tickets answer 404, not 403. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
