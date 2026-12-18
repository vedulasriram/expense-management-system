package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UserDao {

    private final DatabaseConfig databaseConfig;

    public UserDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public Optional<User> findByEmail(String email) {
        String sql = "SELECT id, employee_code, full_name, email, password_hash, role, "
                   + "manager_id, department_id, is_active, must_change_password, created_at "
                   + "FROM users WHERE email = ?";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error while finding user by email", e);
        }
    }

    public Optional<User> findById(Long id) {
        String sql = "SELECT id, employee_code, full_name, email, password_hash, role, "
                   + "manager_id, department_id, is_active, must_change_password, created_at "
                   + "FROM users WHERE id = ?";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error while finding user by id", e);
        }
    }

    public List<User> findAll() {
        String sql = "SELECT id, employee_code, full_name, email, password_hash, role, "
                   + "manager_id, department_id, is_active, must_change_password, created_at "
                   + "FROM users ORDER BY id";

        List<User> users = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                users.add(mapRow(rs));
            }
            return users;
        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing users", e);
        }
    }

    public User save(User user) {
        String sql = "INSERT INTO users (employee_code, full_name, email, password_hash, "
                   + "role, manager_id, department_id, is_active, must_change_password) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, user.getEmployeeCode());
            ps.setString(2, user.getFullName());
            ps.setString(3, user.getEmail());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getRole().name());

            if (user.getManagerId() != null) {
                ps.setLong(6, user.getManagerId());
            } else {
                ps.setNull(6, Types.BIGINT);
            }

            if (user.getDepartmentId() != null) {
                ps.setLong(7, user.getDepartmentId());
            } else {
                ps.setNull(7, Types.BIGINT);
            }

            ps.setBoolean(8, user.isActive());
            ps.setBoolean(9, user.isMustChangePassword());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    user.setId(keys.getLong(1));
                }
            }
            return user;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while saving user", e);
        }
    }

    public void updatePassword(Long userId, String newPasswordHash) {
        String sql = "UPDATE users SET password_hash = ?, must_change_password = FALSE WHERE id = ?";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, newPasswordHash);
            ps.setLong(2, userId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Database error while updating password", e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setEmployeeCode(rs.getString("employee_code"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(Role.valueOf(rs.getString("role")));
        user.setManagerId(rs.getObject("manager_id", Long.class));
        user.setDepartmentId(rs.getObject("department_id", Long.class));
        user.setActive(rs.getBoolean("is_active"));
        user.setMustChangePassword(rs.getBoolean("must_change_password"));

        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) {
            user.setCreatedAt(createdTs.toLocalDateTime());
        }
        return user;
    }

}