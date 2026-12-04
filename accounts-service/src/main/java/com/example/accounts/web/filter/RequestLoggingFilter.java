package com.example.accounts.web.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Runs first on every request:
 *  - takes the caller's X-Request-Id (or makes one) and puts it in the MDC, so
 *    every log line written while serving this request carries it;
 *  - echoes it back in the X-Request-Id response header;
 *  - writes one access-log line with method, path, status and duration.
 */
@Slf4j
@Component
// Runs just inside Spring's tracing filter (HIGHEST_PRECEDENCE + 1), so the trace id
// is already in the MDC when the access-log line is written.
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID_MDC_KEY = "requestId";

    // Accept only safe ids from callers, so nothing odd lands in our logs.
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    /**
     * Don't write access-log lines for stylesheets, the favicon, health probes or
     * metrics scrapes (Kubernetes and Prometheus call them every few seconds; they
     * would drown real traffic).
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/css/") || uri.equals("/favicon.ico")
                || uri.startsWith("/actuator/") || uri.equals("/livez") || uri.equals("/readyz");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String requestId = request.getHeader(REQUEST_ID_HEADER);
        if (requestId == null || !SAFE_ID.matcher(requestId).matches()) {
            requestId = UUID.randomUUID().toString();
        }
        MDC.put(REQUEST_ID_MDC_KEY, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long millis = (System.nanoTime() - start) / 1_000_000;
            log.info("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(),
                    response.getStatus(), millis);
            MDC.remove(REQUEST_ID_MDC_KEY);
        }
    }
}
