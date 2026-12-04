package com.example.metrics;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Business metrics for transfers. In Prometheus they appear as:
 *
 *   transfer_requests_total{outcome="success"}                      transfers that completed
 *   transfer_requests_total{outcome="failure",reason="INSUFFICIENT_BALANCE"}   ... and why others failed
 *   transfer_amount_sum / transfer_amount_count / transfer_amount_max  money moved
 *   transfer_duration_seconds_bucket / _sum / _count{outcome=...}    time spent in the service
 *
 * Transactions per second in PromQL: sum(rate(transfer_requests_total{outcome="success"}[1m]))
 */
@Component
public class TransferMetrics {

    private final MeterRegistry registry;
    private final Counter success;
    private final DistributionSummary amount;

    public TransferMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.success = Counter.builder("transfer.requests")
                .description("Transfer requests by outcome")
                .tag("outcome", "success").tag("reason", "none")
                .register(registry);
        this.amount = DistributionSummary.builder("transfer.amount")
                .description("Amount of money moved by completed transfers")
                .register(registry);
    }

    public Timer.Sample start() {
        return Timer.start(registry);
    }

    public void success(Timer.Sample sample, BigDecimal transferred) {
        success.increment();
        amount.record(transferred.doubleValue());
        sample.stop(timer("success"));
    }

    public void failure(Timer.Sample sample, String reason) {
        Counter.builder("transfer.requests")
                .description("Transfer requests by outcome")
                .tag("outcome", "failure").tag("reason", reason)
                .register(registry)   // returns the existing counter after the first call
                .increment();
        sample.stop(timer("failure"));
    }

    private Timer timer(String outcome) {
        return Timer.builder("transfer.duration")
                .description("Time spent processing a transfer in the service")
                .tag("outcome", outcome)
                .register(registry);
    }
}
