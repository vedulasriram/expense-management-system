package com.expensemanagement.handler;

import com.expensemanagement.model.ApprovalHistory;
import com.expensemanagement.model.Expense;
import com.expensemanagement.model.ExpenseCategory;
import com.expensemanagement.model.Receipt;
import com.expensemanagement.model.Role;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.service.ExpenseService;
import com.expensemanagement.service.ReceiptService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ExpenseHandler implements HttpHandler {

    private final ExpenseService expenseService;
    private final ReceiptService receiptService;
    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    public ExpenseHandler(ExpenseService expenseService,
                          ReceiptService receiptService,
                          JwtService jwtService) {
        this.expenseService = expenseService;
        this.receiptService = receiptService;
        this.jwtService = jwtService;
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
            Long userId = Long.valueOf(claims.getSubject());
            Role role = Role.valueOf(claims.get("role", String.class));

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if ("GET".equalsIgnoreCase(method) && "/api/expenses/categories".equals(path)) {
                handleListCategories(exchange);
            } else if ("POST".equalsIgnoreCase(method) && "/api/expenses".equals(path)) {
                handleSubmit(exchange, userId);
            } else if ("GET".equalsIgnoreCase(method) && "/api/expenses".equals(path)) {
                handleListMine(exchange, userId);
            } else if ("PUT".equalsIgnoreCase(method) && path.matches("/api/expenses/\\d+/withdraw")) {
                handleWithdraw(exchange, extractId(path, 3), userId);
            } else if ("GET".equalsIgnoreCase(method) && path.matches("/api/expenses/\\d+/history")) {
                handleHistory(exchange, extractId(path, 3), userId, role);
            } else if ("POST".equalsIgnoreCase(method) && path.matches("/api/expenses/\\d+/receipts")) {
                handleUploadReceipt(exchange, extractId(path, 3), userId);
            } else if ("GET".equalsIgnoreCase(method) && path.matches("/api/expenses/\\d+/receipts")) {
                handleListReceipts(exchange, extractId(path, 3), userId, role);
            } else if ("GET".equalsIgnoreCase(method) && path.matches("/api/expenses/\\d+/receipts/\\d+")) {
                handleDownloadReceipt(exchange, extractId(path, 3), extractId(path, 5), userId, role);
            } else if ("GET".equalsIgnoreCase(method) && path.matches("/api/expenses/\\d+")) {
                Expense expense = expenseService.getExpenseAuthorized(extractId(path, 3), userId, role);
                sendJson(exchange, 200, toExpenseMap(expense));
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
            sendJson(exchange, 422, Map.of("error", e.getMessage()));
        } catch (Exception e) {
            sendJson(exchange, 500, Map.of("error", "Internal server error"));
        }
    }

    private void handleListCategories(HttpExchange exchange) throws IOException {
        List<Object> result = new ArrayList<>();
        for (ExpenseCategory c : expenseService.listCategories()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", c.getId());
            map.put("name", c.getName());
            map.put("description", c.getDescription());
            result.add(map);
        }
        sendJson(exchange, 200, result);
    }

    private void handleSubmit(HttpExchange exchange, Long userId) throws IOException {
        Map<?, ?> body = objectMapper.readValue(exchange.getRequestBody(), Map.class);
        if (body == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        Long categoryId = body.get("categoryId") != null ? Long.valueOf(body.get("categoryId").toString()) : null;
        BigDecimal amount = body.get("amount") != null ? new BigDecimal(body.get("amount").toString()) : null;
        LocalDate expenseDate = body.get("expenseDate") != null ? LocalDate.parse(body.get("expenseDate").toString()) : null;
        String description = body.get("description") != null ? body.get("description").toString() : null;
        String businessPurpose = body.get("businessPurpose") != null ? body.get("businessPurpose").toString() : null;

        Expense saved = expenseService.submitExpense(userId, categoryId, amount, expenseDate, description, businessPurpose);
        sendJson(exchange, 201, toExpenseMap(saved));
    }

    private void handleListMine(HttpExchange exchange, Long userId) throws IOException {
        List<Object> result = new ArrayList<>();
        for (Expense e : expenseService.listMyExpenses(userId)) {
            result.add(toExpenseMap(e));
        }
        sendJson(exchange, 200, result);
    }

    private void handleWithdraw(HttpExchange exchange, Long expenseId, Long userId) throws IOException {
        Expense updated = expenseService.withdrawExpense(expenseId, userId);
        sendJson(exchange, 200, toExpenseMap(updated));
    }

    private void handleHistory(HttpExchange exchange, Long expenseId, Long userId, Role role) throws IOException {
        List<Object> result = new ArrayList<>();
        for (ApprovalHistory h : expenseService.getHistory(expenseId, userId, role)) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", h.getId());
            map.put("expenseId", h.getExpenseId());
            map.put("actionBy", h.getActionBy());
            map.put("fromStatus", h.getFromStatus() != null ? h.getFromStatus().name() : null);
            map.put("toStatus", h.getToStatus().name());
            map.put("comment", h.getComment());
            map.put("actionAt", h.getActionAt() != null ? h.getActionAt().toString() : null);
            result.add(map);
        }
        sendJson(exchange, 200, result);
    }

    private void handleUploadReceipt(HttpExchange exchange, Long expenseId, Long userId) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType != null && contentType.contains(";")) {
            contentType = contentType.split(";")[0].trim();
        }
        String originalFilename = exchange.getRequestHeaders().getFirst("X-Filename");
        byte[] fileBytes = exchange.getRequestBody().readAllBytes();

        Receipt saved = receiptService.uploadReceipt(expenseId, userId, originalFilename, contentType, fileBytes);
        sendJson(exchange, 201, toReceiptMap(saved));
    }

    private void handleListReceipts(HttpExchange exchange, Long expenseId, Long userId, Role role) throws IOException {
        List<Object> result = new ArrayList<>();
        for (Receipt r : receiptService.listReceipts(expenseId, userId, role)) {
            result.add(toReceiptMap(r));
        }
        sendJson(exchange, 200, result);
    }

    private void handleDownloadReceipt(HttpExchange exchange, Long expenseId, Long receiptId,
                                       Long userId, Role role) throws IOException {
        Receipt receipt = receiptService.getReceiptMetadata(expenseId, receiptId, userId, role);
        byte[] fileBytes = receiptService.readReceiptBytes(receipt);

        exchange.getResponseHeaders().set("Content-Type", receipt.getContentType());
        exchange.getResponseHeaders().set("Content-Disposition",
                "attachment; filename=\"" + receipt.getOriginalFilename() + "\"");
        exchange.sendResponseHeaders(200, fileBytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(fileBytes);
        }
    }

    private Map<String, Object> toReceiptMap(Receipt r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("expenseId", r.getExpenseId());
        map.put("originalFilename", r.getOriginalFilename());
        map.put("contentType", r.getContentType());
        map.put("fileSizeBytes", r.getFileSizeBytes());
        map.put("uploadedAt", r.getUploadedAt() != null ? r.getUploadedAt().toString() : null);
        return map;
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

    private Long extractId(String path, int segmentIndex) {
        String[] parts = path.split("/");
        return Long.valueOf(parts[segmentIndex]);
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