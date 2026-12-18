package de.ticketdesk.reports.web;

import de.ticketdesk.reports.service.ReportService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/admin/reports")
    public String reports(@RequestParam(name = "team", required = false) UUID teamId,
                          @RequestParam(name = "windowDays", defaultValue = "30") int windowDays,
                          Model model) {
        int window = Math.min(Math.max(windowDays, 1), 365);
        model.addAttribute("summary", reportService.summarize(teamId, window));
        model.addAttribute("windowDays", window);
        model.addAttribute("teamId", teamId);
        return "admin/reports";
    }

    @GetMapping(value = "/admin/reports/export.csv", produces = "text/csv")
    public ResponseEntity<byte[]> export(@RequestParam(name = "team", required = false) UUID teamId,
                                         @RequestParam(name = "windowDays", defaultValue = "30") int windowDays) {
        int window = Math.min(Math.max(windowDays, 1), 365);
        String csv = reportService.toCsv(reportService.summarize(teamId, window));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename("ticketdesk-sla-report.csv").build().toString())
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
