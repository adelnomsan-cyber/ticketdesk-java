package de.ticketdesk.reports.service;

import de.ticketdesk.reports.util.CsvSanitizer;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.tickets.persistence.TicketRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SLA metrics: open, overdue and median resolution time per priority. Every figure is derived from
 * the injected clock, so the dashboard, the CSV export and the tests always agree.
 */
@Service
public class ReportService {

    private static final List<TicketStatus> OPEN_STATUSES = List.of(TicketStatus.OPEN, TicketStatus.IN_PROGRESS);

    public record PriorityMetrics(Priority priority, long open, long overdue, long resolved,
                                  Double medianResolutionMinutes) {
    }

    public record SlaSummary(Instant generatedAt, long openTotal, long overdueTotal, List<PriorityMetrics> byPriority,
                             Instant resolutionWindowStart) {
    }

    private final TicketRepository tickets;
    private final Clock clock;

    public ReportService(TicketRepository tickets, Clock clock) {
        this.tickets = tickets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SlaSummary summarize(UUID teamId, int resolutionWindowDays) {
        Instant now = clock.instant();
        Instant from = now.minus(Duration.ofDays(resolutionWindowDays));

        long openTotal = tickets.countByStatusIn(OPEN_STATUSES, teamId);
        long overdueTotal = tickets.countOverdue(OPEN_STATUSES, now, teamId);

        Map<Priority, Long> openByPriority = toMap(tickets.countByPriority(OPEN_STATUSES, teamId));
        Map<Priority, Long> overdueByPriority = toMap(tickets.countOverdueByPriority(OPEN_STATUSES, now, teamId));

        Map<Priority, List<Long>> durationsByPriority = new EnumMap<>(Priority.class);
        for (Priority priority : Priority.values()) {
            durationsByPriority.put(priority, new ArrayList<>());
        }
        for (Object[] row : tickets.findResolutionTimes(from, teamId)) {
            Priority priority = (Priority) row[0];
            Instant createdAt = (Instant) row[1];
            Instant resolvedAt = (Instant) row[2];
            if (createdAt != null && resolvedAt != null) {
                durationsByPriority.get(priority).add(Duration.between(createdAt, resolvedAt).toMinutes());
            }
        }

        List<PriorityMetrics> metrics = new ArrayList<>();
        for (Priority priority : Priority.values()) {
            List<Long> durations = durationsByPriority.get(priority);
            metrics.add(new PriorityMetrics(priority,
                openByPriority.getOrDefault(priority, 0L),
                overdueByPriority.getOrDefault(priority, 0L),
                durations.size(),
                median(durations)));
        }
        return new SlaSummary(now, openTotal, overdueTotal, metrics, from);
    }

    public String toCsv(SlaSummary summary) {
        StringBuilder csv = new StringBuilder();
        csv.append(CsvSanitizer.row("priority", "label", "sla_hours", "open", "overdue",
            "resolved_in_window", "median_resolution_minutes")).append('\n');
        for (PriorityMetrics metric : summary.byPriority()) {
            csv.append(CsvSanitizer.row(metric.priority().name(), metric.priority().label(),
                metric.priority().sla().toHours(), metric.open(), metric.overdue(), metric.resolved(),
                metric.medianResolutionMinutes() == null ? "" : metric.medianResolutionMinutes())).append('\n');
        }
        csv.append(CsvSanitizer.row("TOTAL", "", "", summary.openTotal(), summary.overdueTotal(), "", ""))
            .append('\n');
        return csv.toString();
    }

    private static Map<Priority, Long> toMap(List<Object[]> rows) {
        Map<Priority, Long> map = new EnumMap<>(Priority.class);
        for (Object[] row : rows) {
            map.put((Priority) row[0], ((Number) row[1]).longValue());
        }
        return map;
    }

    private static Double median(List<Long> values) {
        if (values.isEmpty()) {
            return null;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int size = sorted.size();
        if (size % 2 == 1) {
            return sorted.get(size / 2).doubleValue();
        }
        return (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
    }
}
