package de.ticketdesk.auth;

import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Re-checks the account behind an existing session on every request. Without this, a session keeps
 * the authorities it was created with: disabling an account or changing its role would only take
 * effect after the session expired. Static resources and the login page are skipped.
 */
@Component
public class AccountStatusFilter extends OncePerRequestFilter {

    private final UserRepository users;

    public AccountStatusFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
            && authentication.getPrincipal() instanceof AppUserDetails sessionUser) {
            boolean stillValid = users.findByEmail(sessionUser.email())
                .filter(User::isActive)
                .filter(user -> user.getRole() == sessionUser.role())
                .isPresent();
            if (!stillValid) {
                SecurityContextHolder.clearContext();
                if (request.getSession(false) != null) {
                    request.getSession(false).invalidate();
                }
                response.sendRedirect(request.getContextPath() + "/login?disabled");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/css/") || path.startsWith("/actuator/health") || path.equals("/login")
            || path.equals("/error");
    }
}
