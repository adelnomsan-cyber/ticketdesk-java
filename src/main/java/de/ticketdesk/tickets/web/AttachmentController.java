package de.ticketdesk.tickets.web;

import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.common.InvalidInputException;
import de.ticketdesk.tickets.domain.Attachment;
import de.ticketdesk.tickets.service.AttachmentDownload;
import de.ticketdesk.tickets.service.AttachmentService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping("/tickets/{id}/attachments")
    public String upload(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id,
                         @RequestParam(name = "file", required = false) MultipartFile file,
                         RedirectAttributes redirectAttributes) {
        try {
            Attachment attachment = attachmentService.upload(id, user, file);
            redirectAttributes.addFlashAttribute("message",
                "Attached " + attachment.getOriginalFilename() + ".");
        } catch (InvalidInputException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tickets/" + id;
    }

    @GetMapping("/tickets/{id}/attachments/{attachmentId}")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal AppUserDetails user, @PathVariable UUID id,
                                             @PathVariable UUID attachmentId) {
        AttachmentDownload download = attachmentService.download(id, attachmentId, user);
        ContentDisposition disposition = ContentDisposition
            .builder(download.inline() ? "inline" : "attachment")
            .filename(download.attachment().getOriginalFilename(), StandardCharsets.UTF_8)
            .build();
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType(download.attachment().getContentType()))
            .contentLength(download.attachment().getByteSize())
            .cacheControl(CacheControl.noStore())
            .body(download.content());
    }
}
