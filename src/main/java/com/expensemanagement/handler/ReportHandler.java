package com.expensemanagement.handler;

import com.expensemanagement.model.Role;
import com.expensemanagement.security.AuthorizationService;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.service.ReportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;

public class ReportHandler implements HttpHandler {

    private final ReportService reportService;
    private final JwtService jwtService;
    private final AuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    public ReportHandler(ReportService reportService,
                         JwtService jwtService,
                         AuthorizationService authorizationService) {
        this.reportService = reportService;
        this.jwtService = jwtService;
        this.authorizationService = authorizationService;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                sendJson(exchange, 401, Map.of("error", "Missing or invalid Authorization header"));
                return;
            }
            Claims claims = jwtService.verifyToken(authHeader.substring(7));
            Role role = Role.valueOf(claims.get("role", String.class));
            authorizationService.requireRole(role, Role.ADMIN);

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if ("GET".equalsIgnoreCase(method) && "/api/reports/expenses".equals(path)) {
                sendJson(exchange, 200, reportService.getExpenseSummaryAsync());
            } else if ("GET".equalsIgnoreCase(method) && "/api/reports/departments".equals(path)) {
                sendJson(exchange, 200, reportService.getDepartmentReportAsync());
            } else if ("GET".equalsIgnoreCase(method) && "/api/reports/categories".equals(path)) {
                sendJson(exchange, 200, reportService.getCategoryReportAsync());
            } else {
                sendJson(exchange, 404, Map.of("error", "Endpoint not found"));
            }

        } catch (JwtException e) {
            sendJson(exchange, 401, Map.of("error", "Invalid or expired token"));
        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", "Access denied"));
        } catch (Exception e) {
            sendJson(exchange, 500, Map.of("error", "Internal server error"));
        }
    }

    private void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] jsonBytes = objectMapper.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, jsonBytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(jsonBytes);
        }
    }

}