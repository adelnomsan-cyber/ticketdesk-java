package de.ticketdesk.tickets.domain;

public enum CommentVisibility {
    /** Visible to the requester, the support team and administrators. */
    PUBLIC,
    /** Internal agent note: never rendered for the requester. */
    INTERNAL
}
