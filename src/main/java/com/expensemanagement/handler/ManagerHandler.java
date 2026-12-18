package com.expensemanagement.handler;

import com.expensemanagement.model.Expense;
import com.expensemanagement.model.Role;
import com.expensemanagement.security.AuthorizationService;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.service.ApprovalService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ManagerHandler implements HttpHandler {

    private final ApprovalService approvalService;
    private final JwtService jwtService;
    private final AuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    public ManagerHandler(ApprovalService approvalService,
                          JwtService jwtService,
                          AuthorizationService authorizationService) {
        this.approvalService = approvalService;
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
            Long managerId = Long.valueOf(claims.getSubject());
            Role role = Role.valueOf(claims.get("role", String.class));
            authorizationService.requireRole(role, Role.MANAGER, Role.ADMIN);

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if ("GET".equalsIgnoreCase(method) && "/api/manager/expenses/pending".equals(path)) {
                handlePending(exchange, managerId);
            } else if ("PUT".equalsIgnoreCase(method) && path.matches("/api/manager/expenses/\\d+/approve")) {
                Long expenseId = Long.valueOf(path.split("/")[4]);
                String comment = readOptionalComment(exchange);
                Expense updated = approvalService.approveExpense(expenseId, managerId, comment);
                sendJson(exchange, 200, toExpenseMap(updated));
            } else if ("PUT".equalsIgnoreCase(method) && path.matches("/api/manager/expenses/\\d+/reject")) {
                Long expenseId = Long.valueOf(path.split("/")[4]);
                String comment = readOptionalComment(exchange);
                Expense updated = approvalService.rejectExpense(expenseId, managerId, comment);
                sendJson(exchange, 200, toExpenseMap(updated));
            } else {
                sendJson(exchange, 404, Map.of("error", "Endpoint not found"));
            }

        } catch (JwtException e) {
            sendJson(exchange, 401, Map.of("error", "Invalid or expired token"));
        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", e.getMessage()));
        } catch (JsonProcessingException e) {
            sendJson(exchange, 400, Map.of("error", "Invalid JSON request body"));
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            sendJson(exchange, 409, Map.of("error", e.getMessage()));
        } catch (Exception e) {
            sendJson(exchange, 500, Map.of("error", "Internal server error"));
        }
    }

    private void handlePending(HttpExchange exchange, Long managerId) throws IOException {
        List<Object> result = new ArrayList<>();
        for (Expense e : approvalService.listPendingForManager(managerId)) {
            result.add(toExpenseMap(e));
        }
        sendJson(exchange, 200, result);
    }

    private String readOptionalComment(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readAllBytes();
        if (bytes.length == 0) {
            return null;
        }
        Map<?, ?> body = objectMapper.readValue(bytes, Map.class);
        if (body == null || body.get("comment") == null) {
            return null;
        }
        return body.get("comment").toString();
    }

    private Map<String, Object> toExpenseMap(Expense e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", e.getId());
        map.put("employeeId", e.getEmployeeId());
        map.put("categoryId", e.getCategoryId());
        map.put("amount", e.getAmount());
        map.put("expenseDate", e.getExpenseDate() != null ? e.getExpenseDate().toString() : null);
        map.put("description", e.getDescription());
        map.put("businessPurpose", e.getBusinessPurpose());
        map.put("status", e.getStatus() != null ? e.getStatus().name() : null);
        map.put("version", e.getVersion());
        return map;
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