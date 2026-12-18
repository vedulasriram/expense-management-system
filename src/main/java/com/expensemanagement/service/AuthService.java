package com.expensemanagement.service;

import com.expensemanagement.dao.UserDao;
import com.expensemanagement.model.User;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.security.PasswordHasher;

public class AuthService {

    private final UserDao userDao;
    private final PasswordHasher passwordHasher;
    private final JwtService jwtService;

    public AuthService(UserDao userDao, PasswordHasher passwordHasher, JwtService jwtService) {
        this.userDao = userDao;
        this.passwordHasher = passwordHasher;
        this.jwtService = jwtService;
    }

    public String login(String email, String rawPassword) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new SecurityException("Invalid email or password");
        }

        User user = userDao.findByEmail(email.trim())
                .orElseThrow(() -> new SecurityException("Invalid email or password"));

        if (!user.isActive()) {
            throw new SecurityException("Account is deactivated. Please contact your administrator.");
        }

        if (!passwordHasher.verify(rawPassword, user.getPasswordHash())) {
            throw new SecurityException("Invalid email or password");
        }

        return jwtService.generateToken(user);
    }

    public void changePassword(Long userId, String currentPassword, String newPassword) {
        if (currentPassword == null || currentPassword.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("Current password and new password are required");
        }
        if (newPassword.length() < 8) {
            throw new IllegalArgumentException("New password must be at least 8 characters");
        }
        if (currentPassword.equals(newPassword)) {
            throw new IllegalArgumentException("New password must be different from current password");
        }

        User user = userDao.findById(userId)
                .orElseThrow(() -> new SecurityException("User not found"));

        if (!passwordHasher.verify(currentPassword, user.getPasswordHash())) {
            throw new SecurityException("Current password is incorrect");
        }

        String newHash = passwordHasher.hash(newPassword);
        userDao.updatePassword(userId, newHash);
    }

}