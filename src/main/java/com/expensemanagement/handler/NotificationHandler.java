package com.expensemanagement.handler;

import com.expensemanagement.model.Notification;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.service.NotificationService;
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

public class NotificationHandler implements HttpHandler {

    private final NotificationService notificationService;
    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    public NotificationHandler(NotificationService notificationService, JwtService jwtService) {
        this.notificationService = notificationService;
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

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if ("GET".equalsIgnoreCase(method) && "/api/notifications".equals(path)) {
                List<Object> result = new ArrayList<>();
                for (Notification n : notificationService.getUserNotifications(userId)) {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", n.getId());
                    map.put("expenseId", n.getExpenseId());
                    map.put("message", n.getMessage());
                    map.put("read", n.isRead());
                    map.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
                    result.add(map);
                }
                sendJson(exchange, 200, result);
            } else if ("PUT".equalsIgnoreCase(method) && path.matches("/api/notifications/\\d+/read")) {
                Long notificationId = Long.valueOf(path.split("/")[3]);
                boolean updated = notificationService.markAsRead(notificationId, userId);
                if (!updated) {
                    sendJson(exchange, 404, Map.of("error", "Notification not found"));
                    return;
                }
                sendJson(exchange, 200, Map.of("message", "Notification marked as read"));
            } else {
                sendJson(exchange, 404, Map.of("error", "Endpoint not found"));
            }

        } catch (JwtException e) {
            sendJson(exchange, 401, Map.of("error", "Invalid or expired token"));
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