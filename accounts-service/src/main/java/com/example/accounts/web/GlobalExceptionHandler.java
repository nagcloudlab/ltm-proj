package com.example.accounts.web;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.example.accounts.exception.ApiException;
import com.example.accounts.web.filter.RequestLoggingFilter;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/**
 * Turns every exception into an RFC 9457 "problem detail" JSON body:
 *
 * <pre>
 * { "type": "about:blank", "title": "Not Found", "status": 404,
 *   "detail": "Account 999 not found", "instance": "/api/v1/transfers",
 *   "errorCode": "ACCOUNT_NOT_FOUND", "requestId": "...", "traceId": "...", "timestamp": "..." }
 * </pre>
 *
 * Logging rule: 4xx are the client's problem -> WARN, one line, no stack trace.
 * 5xx are ours -> ERROR with the full stack trace. The client never sees a stack trace.
 *
 * Extending ResponseEntityExceptionHandler covers Spring MVC's own errors
 * (405 method not allowed, 415 unsupported media type, 404 no route, ...).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // ---- business errors (404, 400, 422) --------------------------------------

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException ex, HttpServletRequest request) {
        log.warn("Request rejected: {} {} -> {} {}: {}", request.getMethod(), request.getRequestURI(),
                ex.getStatus().value(), ex.getErrorCode(), ex.getMessage());
        return problem(ex.getStatus(), ex.getErrorCode(), ex.getMessage(), request);
    }

    // ---- concurrency (409) ----------------------------------------------------

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleConcurrentUpdate(ObjectOptimisticLockingFailureException ex,
                                                                HttpServletRequest request) {
        log.warn("Concurrent update on {}: {}", ex.getPersistentClassName(), ex.getMessage());
        return problem(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "The account was updated by another request; please retry", request);
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleLockFailure(PessimisticLockingFailureException ex,
                                                           HttpServletRequest request) {
        // Lock wait timeout or deadlock victim: the transaction was rolled back, nothing changed.
        log.warn("Lock conflict on {} {}: {}", request.getMethod(), request.getRequestURI(),
                ex.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "The account is busy with another transfer; please retry", request);
    }

    // ---- infrastructure (503) -------------------------------------------------

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    public ResponseEntity<ProblemDetail> handleDatabaseDown(Exception ex, HttpServletRequest request) {
        log.error("Database unavailable while handling {} {}", request.getMethod(), request.getRequestURI(), ex);
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_UNAVAILABLE",
                "The service is temporarily unavailable; please retry later", request);
    }

    // ---- anything else (500) --------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception while handling {} {}", request.getMethod(), request.getRequestURI(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred; quote the traceId when contacting support", request);
    }

    // ---- Spring MVC errors: refine the two that matter most -------------------

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, Object>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> Map.<String, Object>of(
                        "field", fe.getField(),
                        "message", String.valueOf(fe.getDefaultMessage())))
                .toList();
        ProblemDetail body = ex.getBody();
        body.setDetail("Request validation failed");
        body.setProperty("errorCode", "VALIDATION_FAILED");
        body.setProperty("errors", errors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Don't echo the parser's message: it leaks internal class names.
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status,
                "Request body is missing or is not valid JSON for this endpoint");
        body.setProperty("errorCode", "MALFORMED_REQUEST");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /** Every Spring MVC error passes through here: add our standard fields and log it. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail pd) {
            if (pd.getProperties() == null || !pd.getProperties().containsKey("errorCode")) {
                HttpStatus resolved = HttpStatus.resolve(statusCode.value());
                pd.setProperty("errorCode", resolved != null ? resolved.name() : "HTTP_" + statusCode.value());
            }
            addStandardFields(pd);
            HttpServletRequest servletRequest = request instanceof ServletWebRequest swr ? swr.getRequest() : null;
            String path = servletRequest != null ? servletRequest.getRequestURI() : "";
            String method = servletRequest != null ? servletRequest.getMethod() : "";
            if (pd.getInstance() == null && !path.isEmpty()) {
                pd.setInstance(java.net.URI.create(path));
            }
            log.warn("Request rejected: {} {} -> {} {}: {}", method, path, statusCode.value(),
                    pd.getProperties().get("errorCode"), pd.getDetail());
        }
        return response;
    }

    // ---- helpers --------------------------------------------------------------

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String errorCode, String detail,
                                                  HttpServletRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setInstance(java.net.URI.create(request.getRequestURI()));
        pd.setProperty("errorCode", errorCode);
        addStandardFields(pd);
        return ResponseEntity.status(status).body(pd);
    }

    private void addStandardFields(ProblemDetail pd) {
        pd.setProperty("requestId", MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY));
        // Same id as in Jaeger and in every log line of every service this request touched.
        pd.setProperty("traceId", MDC.get("traceId"));
        pd.setProperty("timestamp", Instant.now());
    }
}
