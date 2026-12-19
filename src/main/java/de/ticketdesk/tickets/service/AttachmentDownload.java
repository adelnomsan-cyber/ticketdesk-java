package de.ticketdesk.tickets.service;

import de.ticketdesk.tickets.domain.Attachment;
import org.springframework.core.io.Resource;

/** One attachment ready to be streamed: the stored row plus the bytes behind it. */
public record AttachmentDownload(Attachment attachment, Resource content) {

    /** Screenshots open in the browser; everything else is offered as a download. */
    public boolean inline() {
        return attachment.isImage();
    }
}
