package com.example.tracing.controller;

import com.example.tracing.service.TransactionService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.GlobalOpenTelemetry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
public class TransactionController {

    @Autowired
    private TransactionService transactionService;

    private final Tracer tracer = GlobalOpenTelemetry.getTracer("demo-tracer");

    @GetMapping("/pay")
    public String pay(@RequestParam String amount) {
        Span span = tracer.spanBuilder("pay-transaction").startSpan();
        try (var scope = span.makeCurrent()) {
            log.info("Controller nhận yêu cầu thanh toán: {}", amount);
            transactionService.processTransaction(amount);
            log.info("Controller hoàn tất phản hồi.");
            return "Thanh toán thành công " + amount + " (TraceId: " + span.getSpanContext().getTraceId() + ")";
        } finally {
            span.end();
        }
    }
}