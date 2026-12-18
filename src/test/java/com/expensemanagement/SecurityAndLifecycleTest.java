package com.expensemanagement;

import com.expensemanagement.model.ExpenseStatus;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import com.expensemanagement.security.AuthorizationService;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.security.PasswordHasher;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SecurityAndLifecycleTest {

    @Test
    void passwordHasherShouldHashAndVerifyCorrectly() {
        PasswordHasher hasher = new PasswordHasher();
        String hash = hasher.hash("Secret@123");

        assertNotEquals("Secret@123", hash);
        assertTrue(hasher.verify("Secret@123", hash));
        assertFalse(hasher.verify("Wrong@123", hash));
    }

    @Test
    void jwtServiceShouldGenerateVerifyAndRejectTamperedTokens() {
        String secret = "unit-test-secret-key-at-least-32-chars!";
        JwtService jwtService = new JwtService(secret, 60_000L);

        User user = new User();
        user.setId(42L);
        user.setEmail("syed@company.com");
        user.setRole(Role.EMPLOYEE);

        String token = jwtService.generateToken(user);
        Claims claims = jwtService.verifyToken(token);

        assertEquals("42", claims.getSubject());
        assertEquals("syed@company.com", claims.get("email", String.class));
        assertEquals("EMPLOYEE", claims.get("role", String.class));

        String tampered = token.substring(0, token.length() - 1) + (token.endsWith("a") ? "b" : "a");
        assertThrows(JwtException.class, () -> jwtService.verifyToken(tampered));
    }

    @Test
    void authorizationServiceShouldAllowValidRoleAndBlockUnauthorizedRole() {
        AuthorizationService authz = new AuthorizationService();

        assertDoesNotThrow(() -> authz.requireRole(Role.ADMIN, Role.ADMIN));
        assertDoesNotThrow(() -> authz.requireRole(Role.MANAGER, Role.MANAGER, Role.ADMIN));
        assertThrows(SecurityException.class, () -> authz.requireRole(Role.EMPLOYEE, Role.ADMIN));
        assertThrows(SecurityException.class, () -> authz.requireRole(Role.EMPLOYEE, Role.MANAGER, Role.ADMIN));
    }

    @Test
    void expenseStatusShouldEnforceValidTransitionsOnly() {
        assertTrue(ExpenseStatus.PENDING.canTransitionTo(ExpenseStatus.APPROVED));
        assertTrue(ExpenseStatus.PENDING.canTransitionTo(ExpenseStatus.REJECTED));
        assertTrue(ExpenseStatus.PENDING.canTransitionTo(ExpenseStatus.WITHDRAWN));

        assertFalse(ExpenseStatus.APPROVED.canTransitionTo(ExpenseStatus.REJECTED));
        assertFalse(ExpenseStatus.REJECTED.canTransitionTo(ExpenseStatus.APPROVED));
        assertFalse(ExpenseStatus.WITHDRAWN.canTransitionTo(ExpenseStatus.APPROVED));
    }

}