package de.ticketdesk.tickets.web;

import de.ticketdesk.tickets.domain.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public class TicketCreateForm {

    @NotBlank(message = "Enter a short title.")
    @Size(min = 5, max = 160, message = "The title needs 5 to 160 characters.")
    private String title;

    @NotBlank(message = "Describe the problem.")
    @Size(min = 10, max = 5000, message = "The description needs 10 to 5000 characters.")
    private String description;

    @NotNull(message = "Choose a category.")
    private UUID categoryId;

    @NotNull(message = "Choose a priority.")
    private Priority priority;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }
}
