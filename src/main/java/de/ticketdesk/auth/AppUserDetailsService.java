package de.ticketdesk.auth;

import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return users.findByEmail(User.normalizeEmail(username))
            .map(AppUserDetails::new)
            .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }
}
