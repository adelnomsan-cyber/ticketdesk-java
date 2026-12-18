package de.ticketdesk.tickets.policy;

import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.users.domain.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Pure status-transition policy. No Spring, no persistence, no clock of its own: the caller passes
 * the current time, so every rule is unit-testable and the web layer cannot invent its own rules.
 *
 * <pre>
 * OPEN          -> IN_PROGRESS   agent, admin (claim / pick up)
 * IN_PROGRESS   -> RESOLVED      agent, admin
 * RESOLVED      -> CLOSED        agent, admin, or the requester on their own ticket
 * RESOLVED      -> OPEN          requester on their own ticket, within the reopen window
 * everything else is rejected; OPEN -> CLOSED directly is never allowed
 * </pre>
 */
public final class TicketPolicy {

    public enum Rejection {
        NONE,
        ILLEGAL_TRANSITION,
        ROLE_NOT_ALLOWED,
        NOT_TICKET_OWNER,
        REOPEN_WINDOW_EXPIRED
    }

    public record Decision(boolean allowed, Rejection reason, String message) {

        static Decision allow() {
            return new Decision(true, Rejection.NONE, "");
        }

        static Decision deny(Rejection reason, String message) {
            return new Decision(false, reason, message);
        }
    }

    private TicketPolicy() {
    }

    public static Decision evaluate(Role actorRole, UUID actorId, UUID requesterId, TicketStatus from,
                                    TicketStatus to, Instant resolvedAt, Instant now, Duration reopenWindow) {
        if (from == to) {
            return Decision.deny(Rejection.ILLEGAL_TRANSITION, "The ticket is already in status " + from + ".");
        }
        if (!isKnownPair(from, to)) {
            return Decision.deny(Rejection.ILLEGAL_TRANSITION,
                "The transition " + from + " -> " + to + " is not part of the workflow.");
        }

        boolean owner = requesterId != null && requesterId.equals(actorId);
        return switch (to) {
            case IN_PROGRESS -> isStaff(actorRole)
                ? Decision.allow()
                : Decision.deny(Rejection.ROLE_NOT_ALLOWED, "Only support agents can start work on a ticket.");
            case RESOLVED -> isStaff(actorRole)
                ? Decision.allow()
                : Decision.deny(Rejection.ROLE_NOT_ALLOWED, "Only support agents can resolve a ticket.");
            case CLOSED -> {
                if (isStaff(actorRole) || (actorRole == Role.REQUESTER && owner)) {
                    yield Decision.allow();
                }
                yield Decision.deny(Rejection.NOT_TICKET_OWNER, "Only the requester or the support team can close this ticket.");
            }
            case OPEN -> {
                if (actorRole != Role.REQUESTER) {
                    yield Decision.deny(Rejection.ROLE_NOT_ALLOWED, "Only the requester can reopen a resolved ticket.");
                }
                if (!owner) {
                    yield Decision.deny(Rejection.NOT_TICKET_OWNER, "Only the requester of this ticket can reopen it.");
                }
                if (resolvedAt == null) {
                    yield Decision.deny(Rejection.ILLEGAL_TRANSITION, "The ticket has no resolution timestamp.");
                }
                if (resolvedAt.plus(reopenWindow).isBefore(now)) {
                    yield Decision.deny(Rejection.REOPEN_WINDOW_EXPIRED,
                        "The reopen window of " + reopenWindow.toDays() + " days has expired.");
                }
                yield Decision.allow();
            }
        };
    }

    private static boolean isKnownPair(TicketStatus from, TicketStatus to) {
        return switch (from) {
            case OPEN -> to == TicketStatus.IN_PROGRESS;
            case IN_PROGRESS -> to == TicketStatus.RESOLVED;
            case RESOLVED -> to == TicketStatus.CLOSED || to == TicketStatus.OPEN;
            case CLOSED -> false;
        };
    }

    private static boolean isStaff(Role role) {
        return role == Role.AGENT || role == Role.ADMIN;
    }
}
