package com.example.web.page;

import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import com.example.web.filter.RequestLoggingFilter;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/**
 * Errors from the HTML pages render templates/error.html instead of JSON.
 * Ordered before GlobalExceptionHandler (the JSON one), and limited to the page
 * controllers, so /api/** keeps returning problem+json.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@ControllerAdvice(assignableTypes = TransferPageController.class)
public class PageExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ModelAndView handle(Exception ex, HttpServletRequest request) {
        HttpStatus status;
        if (ex instanceof ErrorResponse er) {                 // 404, 405, missing parameter, ...
            status = HttpStatus.valueOf(er.getStatusCode().value());
        } else if (ex instanceof TypeMismatchException) {     // e.g. /history?page=abc
            status = HttpStatus.BAD_REQUEST;
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        if (status.is5xxServerError()) {
            log.error("Page error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        } else {
            log.warn("Page request rejected: {} {} -> {}: {}", request.getMethod(), request.getRequestURI(),
                    status.value(), ex.getMessage());
        }

        ModelAndView mav = new ModelAndView("error", status);
        mav.addObject("status", status.value());
        mav.addObject("error", status.getReasonPhrase());
        mav.addObject("message", status.is5xxServerError()
                ? "Something went wrong on our side. Please try again later."
                : "The request could not be processed.");
        mav.addObject("path", request.getRequestURI());
        mav.addObject("requestId", MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY));
        return mav;
    }
}
