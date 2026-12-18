package de.ticketdesk.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AuthController {

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal AppUserDetails user) {
        if (user != null) {
            return "redirect:/";
        }
        return "login";
    }

    /** Role-based landing page after login. */
    @GetMapping("/")
    public String landing(@AuthenticationPrincipal AppUserDetails user) {
        return switch (user.role()) {
            case ADMIN -> "redirect:/admin/reports";
            case AGENT -> "redirect:/agent/queue";
            case REQUESTER -> "redirect:/dashboard";
        };
    }
}
