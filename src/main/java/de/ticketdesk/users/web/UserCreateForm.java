package de.ticketdesk.users.web;

import de.ticketdesk.users.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class UserCreateForm {

    @NotBlank(message = "Enter an email address.")
    private String email;

    @NotBlank(message = "Enter a display name.")
    @Size(max = 120, message = "The display name may not exceed 120 characters.")
    private String displayName;

    @NotNull(message = "Choose a role.")
    private Role role = Role.REQUESTER;

    @NotBlank(message = "Enter an initial password.")
    @Size(min = 12, max = 128, message = "The initial password needs 12 to 128 characters.")
    private String password;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
