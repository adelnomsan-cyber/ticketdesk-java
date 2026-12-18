package de.ticketdesk.tickets.web;

import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.common.InvalidInputException;
import de.ticketdesk.tickets.domain.CommentVisibility;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.tickets.service.CategoryService;
import de.ticketdesk.tickets.service.TicketCreateCommand;
import de.ticketdesk.tickets.service.TicketDetail;
import de.ticketdesk.tickets.service.TicketFilter;
import de.ticketdesk.tickets.service.TicketService;
import de.ticketdesk.users.domain.Role;
import de.ticketdesk.users.service.UserService;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TicketController {

    private static final int PAGE_SIZE = 15;

    private final TicketService ticketService;
    private final CategoryService categoryService;
    private final UserService userService;
    private final Clock clock;

    public TicketController(TicketService ticketService, CategoryService categoryService, UserService userService,
                            Clock clock) {
        this.ticketService = ticketService;
        this.categoryService = categoryService;
        this.userService = userService;
        this.clock = clock;
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal AppUserDetails user, Model model) {
        if (user.role() == Role.ADMIN) {
            return "redirect:/admin/reports";
        }
        if (user.role() == Role.AGENT) {
            return "redirect:/agent/queue";
        }
        Instant now = clock.instant();
        List<Ticket> recent = ticketService.recentForRequester(user.id(), 8);
        model.addAttribute("openCount", ticketService.countForRequester(user.id(),
            List.of(TicketStatus.OPEN, TicketStatus.IN_PROGRESS)));
        model.addAttribute("resolvedCount", ticketService.countForRequester(user.id(),
            List.of(TicketStatus.RESOLVED)));
        model.addAttribute("closedCount", ticketService.countForRequester(user.id(), List.of(TicketStatus.CLOSED)));
        model.addAttribute("tickets", recent.stream().map(t -> TicketRow.of(t, now)).toList());
        model.addAttribute("now", now);
        return "dashboard";
    }

    @GetMapping("/tickets")
    public String list(@AuthenticationPrincipal AppUserDetails user,
                       @RequestParam(name = "status", required = false) String statusParam,
                       @RequestParam(name = "priority", required = false) String priorityParam,
                       @RequestParam(name = "q", required = false) String query,
                       @RequestParam(name = "page", defaultValue = "0") int page,
                       Model model) {
        TicketStatus status = parseEnum(TicketStatus.class, statusParam);
        Priority priority = parseEnum(Priority.class, priorityParam);
        TicketFilter filter = new TicketFilter(status, priority, query);
        Page<Ticket> result = ticketService.search(user, filter, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        Instant now = clock.instant();
        model.addAttribute("rows", result.getContent().stream().map(t -> TicketRow.of(t, now)).toList());
        model.addAttribute("page", result);
        model.addAttribute("filter", filter);
        model.addAttribute("statuses", TicketStatus.values());
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("now", now);
        model.addAttribute("queueMode", false);
        return "tickets/list";
    }

    @GetMapping("/agent/queue")
    public String queue(@AuthenticationPrincipal AppUserDetails user,
                        @RequestParam(name = "priority", required = false) String priorityParam,
                        @RequestParam(name = "status", required = false) String statusParam,
                        @RequestParam(name = "q", required = false) String query,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        Model model) {
        TicketStatus status = parseEnum(TicketStatus.class, statusParam);
        Priority priority = parseEnum(Priority.class, priorityParam);
        TicketFilter filter = new TicketFilter(status, priority, query);
        Page<Ticket> result = ticketService.search(user, filter, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        Instant now = clock.instant();
        model.addAttribute("rows", result.getContent().stream().map(t -> TicketRow.of(t, now)).toList());
        model.addAttribute("page", result);
        model.addAttribute("filter", filter);
        model.addAttribute("statuses", TicketStatus.values());
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("now", now);
        model.addAttribute("queueMode", true);
        return "tickets/list";
    }

    @GetMapping("/tickets/new")
    public String newTicket(@AuthenticationPrincipal AppUserDetails user, Model model) {
        if (user.role() == Role.AGENT) {
            return "redirect:/agent/queue";
        }
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new TicketCreateForm());
        }
        model.addAttribute("categories", categoryService.active());
        model.addAttribute("priorities", Priority.values());
        return "tickets/new";
    }

    @PostMapping("/tickets")
    public String create(@AuthenticationPrincipal AppUserDetails user,
                         @Valid @ModelAttribute("form") TicketCreateForm form,
                         BindingResult bindingResult, Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("categories", categoryService.active());
            model.addAttribute("priorities", Priority.values());
            return "tickets/new";
        }
        Ticket ticket = ticketService.create(user,
            new TicketCreateCommand(form.getTitle(), form.getDescription(), form.getCategoryId(), form.getPriority()));
        redirectAttributes.addFlashAttribute("message", "Ticket " + ticket.getRef() + " created.");
        return "redirect:/tickets/" + ticket.getId();
    }

    @GetMapping("/tickets/{id}")
    public String detail(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id, Model model) {
        TicketDetail detail = ticketService.detail(id, user);
        model.addAttribute("detail", detail);
        model.addAttribute("row", TicketRow.of(detail.ticket(), clock.instant()));
        model.addAttribute("commentForm", new CommentForm());
        model.addAttribute("statuses", detail.availableTransitions());
        model.addAttribute("now", clock.instant());
        if (user.role() == Role.ADMIN) {
            model.addAttribute("agents", userService.agents());
        }
        return "tickets/detail";
    }

    @PostMapping("/tickets/{id}/claim")
    public String claim(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id,
                        RedirectAttributes redirectAttributes) {
        Ticket ticket = ticketService.claim(id, user);
        redirectAttributes.addFlashAttribute("message", "You claimed " + ticket.getRef() + ".");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/transition")
    public String transition(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id,
                             @RequestParam("status") TicketStatus target,
                             @RequestParam("version") long version,
                             RedirectAttributes redirectAttributes) {
        Ticket ticket = ticketService.transition(id, user, target, version);
        redirectAttributes.addFlashAttribute("message",
            "Ticket " + ticket.getRef() + " is now " + ticket.getStatus() + ".");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/comments")
    public String comment(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id,
                          @Valid @ModelAttribute("commentForm") CommentForm form, BindingResult bindingResult,
                          Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            TicketDetail detail = ticketService.detail(id, user);
            model.addAttribute("detail", detail);
            model.addAttribute("row", TicketRow.of(detail.ticket(), clock.instant()));
            model.addAttribute("statuses", detail.availableTransitions());
            model.addAttribute("now", clock.instant());
            if (user.role() == Role.ADMIN) {
                model.addAttribute("agents", userService.agents());
            }
            return "tickets/detail";
        }
        CommentVisibility visibility = form.getVisibility() == null ? CommentVisibility.PUBLIC : form.getVisibility();
        ticketService.addComment(id, user, form.getBody(), visibility);
        redirectAttributes.addFlashAttribute("message", "Comment added.");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/assign")
    public String assign(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id,
                         @RequestParam("agentId") UUID agentId, RedirectAttributes redirectAttributes) {
        Ticket ticket = ticketService.assign(id, user, agentId);
        redirectAttributes.addFlashAttribute("message", "Ticket " + ticket.getRef() + " reassigned.");
        return "redirect:/tickets/" + id;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidInputException("Unknown filter value: " + value);
        }
    }
}
