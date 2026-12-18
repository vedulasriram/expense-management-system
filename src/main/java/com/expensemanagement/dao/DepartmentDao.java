package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.Department;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DepartmentDao {

    private final DatabaseConfig databaseConfig;

    public DepartmentDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public Department save(Department department) {
        String sql = "INSERT INTO departments (name, description, is_active) VALUES (?, ?, ?)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, department.getName());
            ps.setString(2, department.getDescription());
            ps.setBoolean(3, department.isActive());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    department.setId(keys.getLong(1));
                }
            }
            return department;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while saving department", e);
        }
    }

    public Optional<Department> findById(Long id) {
        String sql = "SELECT id, name, description, is_active, created_at "
                   + "FROM departments WHERE id = ?";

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
            throw new RuntimeException("Database error while finding department by id", e);
        }
    }

    public List<Department> findAll() {
        String sql = "SELECT id, name, description, is_active, created_at "
                   + "FROM departments ORDER BY id";

        List<Department> departments = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                departments.add(mapRow(rs));
            }
            return departments;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing departments", e);
        }
    }

    private Department mapRow(ResultSet rs) throws SQLException {
        Department dept = new Department();
        dept.setId(rs.getLong("id"));
        dept.setName(rs.getString("name"));
        dept.setDescription(rs.getString("description"));
        dept.setActive(rs.getBoolean("is_active"));

        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) {
            dept.setCreatedAt(createdTs.toLocalDateTime());
        }
        return dept;
    }

}