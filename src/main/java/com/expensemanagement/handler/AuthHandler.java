package com.expensemanagement.handler;

import com.expensemanagement.model.Role;
import com.expensemanagement.security.AuthorizationService;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.service.AuthService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;

public class AuthHandler implements HttpHandler {

    private final AuthService authService;
    private final JwtService jwtService;
    private final AuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    public AuthHandler(AuthService authService,
                       JwtService jwtService,
                       AuthorizationService authorizationService) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.authorizationService = authorizationService;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if ("POST".equalsIgnoreCase(method) && "/api/auth/login".equals(path)) {
            handleLogin(exchange);
        } else if ("GET".equalsIgnoreCase(method) && "/api/auth/me".equals(path)) {
            handleMe(exchange);
        } else if ("POST".equalsIgnoreCase(method) && "/api/auth/change-password".equals(path)) {
            handleChangePassword(exchange);
        } else {
            sendJson(exchange, 404, Map.of("error", "Endpoint not found"));
        }
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        try {
            Map<?, ?> requestBody = objectMapper.readValue(exchange.getRequestBody(), Map.class);
            if (requestBody == null) {
                sendJson(exchange, 400, Map.of("error", "Request body cannot be null"));
                return;
            }
            String email = getString(requestBody, "email");
            String password = getString(requestBody, "password");

            String token = authService.login(email, password);
            sendJson(exchange, 200, Map.of("token", token));

        } catch (SecurityException e) {
            sendJson(exchange, 401, Map.of("error", e.getMessage()));
        } catch (JsonProcessingException e) {
            sendJson(exchange, 400, Map.of("error", "Invalid JSON request body"));
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", "Invalid login request"));
        }
    }

    private void handleMe(HttpExchange exchange) throws IOException {
        try {
            Claims claims = authenticate(exchange);
            if (claims == null) {
                return;
            }

            Role role = Role.valueOf(claims.get("role", String.class));
            authorizationService.requireRole(role, Role.EMPLOYEE, Role.MANAGER, Role.ADMIN);

            sendJson(exchange, 200, Map.of(
                    "userId", claims.getSubject(),
                    "email", claims.get("email", String.class),
                    "role", role.name()
            ));

        } catch (JwtException | IllegalArgumentException e) {
            sendJson(exchange, 401, Map.of("error", "Invalid or expired token"));
        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", e.getMessage()));
        }
    }

    private void handleChangePassword(HttpExchange exchange) throws IOException {
        try {
            Claims claims = authenticate(exchange);
            if (claims == null) {
                return;
            }

            Map<?, ?> body = objectMapper.readValue(exchange.getRequestBody(), Map.class);
            if (body == null) {
                sendJson(exchange, 400, Map.of("error", "Request body cannot be null"));
                return;
            }

            Long userId = Long.valueOf(claims.getSubject());
            String currentPassword = getString(body, "currentPassword");
            String newPassword = getString(body, "newPassword");

            authService.changePassword(userId, currentPassword, newPassword);
            sendJson(exchange, 200, Map.of("message", "Password updated successfully"));

        } catch (JwtException e) {
            sendJson(exchange, 401, Map.of("error", "Invalid or expired token"));
        } catch (SecurityException e) {
            sendJson(exchange, 401, Map.of("error", e.getMessage()));
        } catch (JsonProcessingException e) {
            sendJson(exchange, 400, Map.of("error", "Invalid JSON request body"));
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        }
    }

    private Claims authenticate(HttpExchange exchange) throws IOException {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            sendJson(exchange, 401, Map.of("error", "Missing or invalid Authorization header"));
            return null;
        }
        return jwtService.verifyToken(authHeader.substring(7));
    }

    private String getString(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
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