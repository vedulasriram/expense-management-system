package com.expensemanagement.handler;

import com.expensemanagement.model.Department;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import com.expensemanagement.security.AuthorizationService;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.service.AdminService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class AdminHandler implements HttpHandler {

    private final AdminService adminService;
    private final JwtService jwtService;
    private final AuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    public AdminHandler(AdminService adminService,
                        JwtService jwtService,
                        AuthorizationService authorizationService) {
        this.adminService = adminService;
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
            Role role;
            try {
                role = Role.valueOf(claims.get("role", String.class));
            } catch (IllegalArgumentException | NullPointerException e) {
                sendJson(exchange, 401, Map.of("error", "Invalid token role"));
                return;
            }

            authorizationService.requireRole(role, Role.ADMIN);

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if ("POST".equalsIgnoreCase(method) && "/api/admin/departments".equals(path)) {
                handleCreateDepartment(exchange);
            } else if ("GET".equalsIgnoreCase(method) && "/api/admin/departments".equals(path)) {
                handleListDepartments(exchange);
            } else if ("POST".equalsIgnoreCase(method) && "/api/admin/employees".equals(path)) {
                handleCreateEmployee(exchange);
            } else if ("GET".equalsIgnoreCase(method) && "/api/admin/employees".equals(path)) {
                handleListEmployees(exchange);
            } else {
                sendJson(exchange, 404, Map.of("error", "Endpoint not found"));
            }

        } catch (JwtException e) {
            sendJson(exchange, 401, Map.of("error", "Invalid or expired token"));
        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", "Access denied"));
        } catch (JsonProcessingException e) {
            sendJson(exchange, 400, Map.of("error", "Invalid JSON request body"));
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage() != null ? e.getMessage() : "Invalid request"));
        } catch (Exception e) {
            sendJson(exchange, 500, Map.of("error", "Internal server error"));
        }
    }

    private void handleCreateDepartment(HttpExchange exchange) throws IOException {
        Map<?, ?> body = objectMapper.readValue(exchange.getRequestBody(), Map.class);
        if (body == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        Department dept = adminService.createDepartment(getString(body, "name"), getString(body, "description"));
        sendJson(exchange, 201, toDepartmentMap(dept));
    }

    private void handleListDepartments(HttpExchange exchange) throws IOException {
        var result = adminService.listDepartments().stream()
                .map(this::toDepartmentMap)
                .toList();
        sendJson(exchange, 200, result);
    }

    private void handleCreateEmployee(HttpExchange exchange) throws IOException {
        Map<?, ?> body = objectMapper.readValue(exchange.getRequestBody(), Map.class);
        if (body == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        String roleStr = getString(body, "role");
        Role role = (roleStr != null && !roleStr.isBlank())
                ? Role.valueOf(roleStr.trim().toUpperCase(Locale.ROOT))
                : null;

        User created = adminService.createUser(
                getString(body, "employeeCode"),
                getString(body, "fullName"),
                getString(body, "email"),
                getString(body, "password"),
                role,
                getLong(body, "managerId"),
                getLong(body, "departmentId")
        );
        sendJson(exchange, 201, toUserMap(created));
    }

    private void handleListEmployees(HttpExchange exchange) throws IOException {
        var result = adminService.listUsers().stream()
                .map(this::toUserMap)
                .toList();
        sendJson(exchange, 200, result);
    }

    private Map<String, Object> toDepartmentMap(Department d) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", d.getId());
        map.put("name", d.getName());
        map.put("description", d.getDescription());
        map.put("active", d.isActive());
        return map;
    }

    private Map<String, Object> toUserMap(User u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId());
        map.put("employeeCode", u.getEmployeeCode());
        map.put("fullName", u.getFullName());
        map.put("email", u.getEmail());
        map.put("role", u.getRole() != null ? u.getRole().name() : null);
        map.put("managerId", u.getManagerId());
        map.put("departmentId", u.getDepartmentId());
        map.put("active", u.isActive());
        map.put("mustChangePassword", u.isMustChangePassword());
        return map;
    }

    private String getString(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private Long getLong(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value != null ? Long.valueOf(value.toString()) : null;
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