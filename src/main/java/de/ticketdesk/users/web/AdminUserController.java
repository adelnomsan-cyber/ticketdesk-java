package de.ticketdesk.users.web;

import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.users.domain.Membership;
import de.ticketdesk.users.domain.Role;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.service.UserService;
import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/admin/users")
    public String users(Model model) {
        List<User> users = userService.allUsers();
        Map<UUID, String> teamNames = new HashMap<>();
        for (User user : users) {
            teamNames.put(user.getId(), userService.membershipsOf(user.getId()).stream()
                .map(Membership::getTeam)
                .map(team -> team.getName())
                .sorted()
                .reduce((a, b) -> a + ", " + b)
                .orElse(""));
        }
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new UserCreateForm());
        }
        model.addAttribute("users", users);
        model.addAttribute("teamNames", teamNames);
        model.addAttribute("teams", userService.allTeams());
        model.addAttribute("roles", Role.values());
        return "admin/users";
    }

    @PostMapping("/admin/users")
    public String create(@AuthenticationPrincipal AppUserDetails actor,
                         @Valid @ModelAttribute("form") UserCreateForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return users(model);
        }
        User created = userService.create(actor, form.getEmail(), form.getDisplayName(), form.getRole(),
            form.getPassword());
        redirectAttributes.addFlashAttribute("message", "Account " + created.getEmail() + " created.");
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/status")
    public String changeStatus(@AuthenticationPrincipal AppUserDetails actor, @PathVariable UUID id,
                               @RequestParam("active") boolean active, RedirectAttributes redirectAttributes) {
        User user = userService.changeStatus(actor, id, active);
        redirectAttributes.addFlashAttribute("message",
            "Account " + user.getEmail() + (active ? " enabled." : " disabled."));
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/role")
    public String changeRole(@AuthenticationPrincipal AppUserDetails actor, @PathVariable UUID id,
                             @RequestParam("role") Role role, RedirectAttributes redirectAttributes) {
        User user = userService.changeRole(actor, id, role);
        redirectAttributes.addFlashAttribute("message", "Role of " + user.getEmail() + " is now " + role + ".");
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/teams")
    public String changeTeams(@AuthenticationPrincipal AppUserDetails actor, @PathVariable UUID id,
                              @RequestParam(name = "teamIds", required = false) List<UUID> teamIds,
                              RedirectAttributes redirectAttributes) {
        userService.setTeams(actor, id, teamIds == null ? List.of() : teamIds);
        redirectAttributes.addFlashAttribute("message", "Team membership updated.");
        return "redirect:/admin/users";
    }
}
