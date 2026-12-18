package de.ticketdesk.tickets.web;

import de.ticketdesk.tickets.domain.CommentVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommentForm {

    @NotBlank(message = "Enter a comment.")
    @Size(max = 4000, message = "A comment may not exceed 4000 characters.")
    private String body;

    private CommentVisibility visibility = CommentVisibility.PUBLIC;

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public CommentVisibility getVisibility() {
        return visibility;
    }

    public void setVisibility(CommentVisibility visibility) {
        this.visibility = visibility;
    }
}
