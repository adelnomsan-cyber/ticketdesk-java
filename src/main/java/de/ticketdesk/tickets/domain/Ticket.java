package de.ticketdesk.tickets.domain;

import de.ticketdesk.users.domain.Team;
import de.ticketdesk.users.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 24)
    private String ref;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private User assignedTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TicketStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Ticket() {
    }

    public Ticket(UUID id, String ref, String title, String description, Category category, User requester, Team team,
                  Priority priority, TicketStatus status, Instant dueAt, Instant resolvedAt, Instant createdAt) {
        this.id = id;
        this.ref = ref;
        this.title = title;
        this.description = description;
        this.category = category;
        this.requester = requester;
        this.team = team;
        this.priority = priority;
        this.status = status;
        this.dueAt = dueAt;
        this.resolvedAt = resolvedAt;
        this.createdAt = createdAt;
    }

    /** OPEN -> IN_PROGRESS. The assigned agent owns the ticket from here on. */
    public void startProgress(User agent) {
        if (agent != null) {
            this.assignedTo = agent;
        }
        this.status = TicketStatus.IN_PROGRESS;
    }

    public void resolve(Instant now) {
        this.status = TicketStatus.RESOLVED;
        this.resolvedAt = now;
    }

    public void close() {
        this.status = TicketStatus.CLOSED;
    }

    /** RESOLVED -> OPEN. The SLA clock restarts with the current priority. */
    public void reopen(Instant now, Instant newDueAt) {
        this.status = TicketStatus.OPEN;
        this.resolvedAt = null;
        this.dueAt = newDueAt;
    }

    public void assignTo(User agent) {
        this.assignedTo = agent;
    }

    public UUID getId() {
        return id;
    }

    public String getRef() {
        return ref;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public User getRequester() {
        return requester;
    }

    public Team getTeam() {
        return team;
    }

    public User getAssignedTo() {
        return assignedTo;
    }

    public Priority getPriority() {
        return priority;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
