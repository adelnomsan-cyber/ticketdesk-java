package de.ticketdesk.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

/** Maps domain failures to honest HTTP status codes and a small error page. */
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView notFound(ResourceNotFoundException ex) {
        return errorView(HttpStatus.NOT_FOUND, "Not found", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ModelAndView conflict(ConflictException ex) {
        return errorView(HttpStatus.CONFLICT, "The action was rejected", ex.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ModelAndView staleVersion(OptimisticLockingFailureException ex) {
        return errorView(HttpStatus.CONFLICT, "The action was rejected",
            "Another user changed this record at the same moment. Reload and try again.");
    }

    @ExceptionHandler(InvalidInputException.class)
    public ModelAndView invalid(InvalidInputException ex) {
        return errorView(HttpStatus.BAD_REQUEST, "Invalid input", ex.getMessage());
    }

    private ModelAndView errorView(HttpStatus status, String title, String message) {
        ModelAndView view = new ModelAndView("error/error");
        view.setStatus(status);
        view.addObject("status", status.value());
        view.addObject("title", title);
        view.addObject("message", message == null ? status.getReasonPhrase() : message);
        return view;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView uploadTooLarge(MaxUploadSizeExceededException ex) {
        ModelAndView view = errorView(HttpStatus.PAYLOAD_TOO_LARGE, "File too large",
            "Attachments may not be larger than 10 MB.");
        view.setStatus(HttpStatus.PAYLOAD_TOO_LARGE);
        return view;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView unexpected(Exception ex, HttpServletRequest request) {
        ModelAndView view = new ModelAndView("error/error");
        view.setStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        view.addObject("status", 500);
        view.addObject("title", "Unexpected error");
        view.addObject("message", "Something went wrong. The action was not applied.");
        return view;
    }
}
