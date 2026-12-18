package de.ticketdesk.audit.web;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.domain.AuditEvent;
import de.ticketdesk.audit.persistence.AuditEventRepository;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.UserRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuditController {

    private final AuditEventRepository auditEvents;
    private final UserRepository users;

    public AuditController(AuditEventRepository auditEvents, UserRepository users) {
        this.auditEvents = auditEvents;
        this.users = users;
    }

    @GetMapping("/admin/audit")
    public String audit(@RequestParam(name = "action", required = false) String actionParam,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        Model model) {
        AuditAction action = null;
        if (actionParam != null && !actionParam.isBlank()) {
            try {
                action = AuditAction.valueOf(actionParam.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                action = null;
            }
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), 25);
        Page<AuditEvent> events = action == null
            ? auditEvents.findAllByOrderByCreatedAtDesc(pageable)
            : auditEvents.findByActionOrderByCreatedAtDesc(action, pageable);

        Map<UUID, String> actors = new HashMap<>();
        for (User user : users.findAll()) {
            actors.put(user.getId(), user.getDisplayName());
        }
        model.addAttribute("events", events);
        model.addAttribute("actors", actors);
        model.addAttribute("actions", AuditAction.values());
        model.addAttribute("selectedAction", action);
        return "admin/audit";
    }
}
