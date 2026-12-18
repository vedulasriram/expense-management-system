package com.expensemanagement.security;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

public class RequestLoggingFilter implements HttpHandler {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    private final HttpHandler delegate;

    public RequestLoggingFilter(HttpHandler delegate) {
        this.delegate = delegate;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        long startMs = System.currentTimeMillis();
        MDC.put("requestId", requestId);
        exchange.getResponseHeaders().set("X-Request-Id", requestId);

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        log.info("Incoming request: {} {}", method, path);

        try {
            delegate.handle(exchange);
        } finally {
            long durationMs = System.currentTimeMillis() - startMs;
            log.info("Completed request: {} {} in {} ms", method, path, durationMs);
            MDC.clear();
        }
    }

}