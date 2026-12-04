package com.example.client;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.example.web.filter.RequestLoggingFilter;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calls accounts-service over HTTP.
 *
 * The RestClient is built from Spring Boot's RestClient.Builder, which is already
 * instrumented: every call becomes a client span, and the W3C "traceparent" header
 * is added so accounts-service continues the SAME trace. We also forward
 * X-Request-Id so both services' logs share it.
 */
@Slf4j
@Component
public class HttpAccountsClient implements AccountsClient {

    private final RestClient rest;
    private final JsonMapper json = JsonMapper.builder().build();

    public HttpAccountsClient(RestClient.Builder builder,
                              @Value("${accounts-service.url:http://localhost:8081}") String baseUrl,
                              @Value("${accounts-service.timeout:3s}") Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.rest = builder
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    String requestId = MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY);
                    if (requestId != null) {
                        request.getHeaders().set(RequestLoggingFilter.REQUEST_ID_HEADER, requestId);
                    }
                    return execution.execute(request, body);
                })
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    throw toException(request.getMethod() + " " + request.getURI().getPath(), response);
                })
                .build();
    }

    @Override
    public AccountInfo getAccount(String accountNumber) {
        return call("get account " + accountNumber, () -> rest.get()
                .uri("/api/v1/accounts/{accountNumber}", accountNumber)
                .retrieve()
                .body(AccountInfo.class));
    }

    @Override
    public List<AccountInfo> listAccounts() {
        return call("list accounts", () -> rest.get()
                .uri("/api/v1/accounts")
                .retrieve()
                .body(new ParameterizedTypeReference<List<AccountInfo>>() { }));
    }

    @Override
    public void moveFunds(String fromAccount, String toAccount, BigDecimal amount) {
        call("move funds", () -> rest.post()
                .uri("/api/v1/fund-movements")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fromAccount", fromAccount, "toAccount", toAccount, "amount", amount))
                .retrieve()
                .toBodilessEntity());
    }

    private <T> T call(String what, java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException ex) {   // connection refused, timeout, ...
            log.error("accounts-service unreachable during '{}': {}", what, ex.getMessage());
            throw new AccountsServiceUnavailableException("accounts-service is not reachable; please retry later", ex);
        }
    }

    /** 4xx -> pass the downstream problem through; 5xx -> 503. */
    private RuntimeException toException(String call, ClientHttpResponse response) {
        try {
            HttpStatus status = HttpStatus.valueOf(response.getStatusCode().value());
            String body = new String(response.getBody().readAllBytes());
            if (status.is4xxClientError()) {
                Map<?, ?> problem = json.readValue(body, Map.class);
                Object code0 = problem.get("errorCode");
                Object detail0 = problem.get("detail");
                String code = code0 != null ? code0.toString() : status.name();
                String detail = detail0 != null ? detail0.toString() : status.getReasonPhrase();
                log.warn("accounts-service rejected {}: {} {} - {}", call, status.value(), code, detail);
                return new DownstreamApiException(status, code, detail);
            }
            log.error("accounts-service failed {}: {} {}", call, status.value(), body);
            return new AccountsServiceUnavailableException(
                    "accounts-service failed (" + status.value() + "); please retry later", null);
        } catch (java.io.IOException | RuntimeException ex) {
            return new AccountsServiceUnavailableException("accounts-service returned an unreadable response", ex);
        }
    }
}
