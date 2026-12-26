package com.studentrecords.controller;

import com.studentrecords.exception.ApplicationException;
import com.studentrecords.exception.DatabaseUnavailableException;
import com.studentrecords.exception.InvalidFilterException;
import com.studentrecords.exception.QuizAttemptNotFoundException;
import com.studentrecords.exception.QuizNotFoundException;
import com.studentrecords.exception.StudentNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * Maps exceptions to friendly pages (HTML) or RFC 7807 problem details (JSON).
 * Technical details are logged, never rendered: no stack traces, SQL text or
 * credentials reach the browser.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String ERROR_VIEW = "error/error";

    @ExceptionHandler(StudentNotFoundException.class)
    public Object handleStudentNotFound(StudentNotFoundException ex, HttpServletRequest request) {
        return render(request, HttpStatus.NOT_FOUND, "Student not found", ex.getMessage(),
                "The record may have been deleted by another administrator.");
    }

    @ExceptionHandler({QuizNotFoundException.class, QuizAttemptNotFoundException.class})
    public Object handleQuizNotFound(ApplicationException ex, HttpServletRequest request) {
        return render(request, HttpStatus.NOT_FOUND, "Quiz not found", ex.getMessage(),
                "It may have been removed or is not available to this account.");
    }

    @ExceptionHandler({InvalidFilterException.class, TypeMismatchException.class, BindException.class})
    public Object handleBadRequest(Exception ex, HttpServletRequest request) {
        log.debug("Rejected invalid request parameter for {}: {}", request.getRequestURI(), ex.getMessage());
        String message = ex instanceof InvalidFilterException
                ? ex.getMessage()
                : "One of the filter values is not valid. Please adjust the filters and try again.";
        return render(request, HttpStatus.BAD_REQUEST, "Invalid filter values", message,
                "Clear the filters to start again.");
    }

    @ExceptionHandler({DatabaseUnavailableException.class, DataAccessResourceFailureException.class,
            QueryTimeoutException.class, TransientDataAccessException.class, CannotCreateTransactionException.class})
    public Object handleDatabaseUnavailable(RuntimeException ex, HttpServletRequest request) {
        log.error("Database unavailable while handling {}: {}", request.getRequestURI(), ex.getClass().getSimpleName());
        return render(request, HttpStatus.SERVICE_UNAVAILABLE, "Service temporarily unavailable",
                "The student database cannot be reached right now. Please retry in a moment.",
                "If this keeps happening, an administrator should check the PostgreSQL connection.");
    }

    @ExceptionHandler(DataAccessException.class)
    public Object handleDataAccess(DataAccessException ex, HttpServletRequest request) {
        log.error("Database error while handling {}: {}", request.getRequestURI(), ex.getClass().getSimpleName());
        return render(request, HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed",
                "The database rejected the operation. Please try again.",
                "No changes were partially applied; database writes are transactional.");
    }

    @ExceptionHandler(ApplicationException.class)
    public Object handleApplication(ApplicationException ex, HttpServletRequest request) {
        log.warn("Application error while handling {}: {}", request.getRequestURI(), ex.getMessage());
        return render(request, HttpStatus.CONFLICT, "Action not completed", ex.getMessage(),
                "Review the record and try again.");
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public Object handleMissingPage(HttpServletRequest request) {
        return render(request, HttpStatus.NOT_FOUND, "Page not found",
                "This page does not exist.", "Check the address or return to your dashboard.");
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public Object oversized(HttpServletRequest request) {
        return render(request,HttpStatus.PAYLOAD_TOO_LARGE,"CSV too large","This upload exceeds the configured limit.",
                "Split the CSV into smaller files and keep the headings in each file.");
    }

    // A client navigating away can close a font or file stream after the headers were sent.
    @ExceptionHandler(org.apache.catalina.connector.ClientAbortException.class)
    public void disconnected(org.apache.catalina.connector.ClientAbortException ex,
                             jakarta.servlet.http.HttpServletResponse response) {
        log.debug("Client closed a download");
    }

    @ExceptionHandler(Exception.class)
    public Object handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error while handling {}", request.getRequestURI(), ex);
        return render(request, HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong",
                "An unexpected error occurred while processing the request.",
                "Please retry. If it persists, contact the system administrator.");
    }

    private Object render(HttpServletRequest request, HttpStatus status, String title, String message, String hint) {
        if (wantsJson(request)) {
            ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
            detail.setTitle(title);
            detail.setProperty("hint", hint);
            return ResponseEntity.status(status).body(detail);
        }
        ModelAndView view = new ModelAndView(ERROR_VIEW, status);
        view.addObject("status", status.value());
        view.addObject("title", title);
        view.addObject("message", message);
        view.addObject("hint", hint);
        return view;
    }

    private static boolean wantsJson(HttpServletRequest request) {
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        return accept != null && accept.contains("application/json");
    }
}
