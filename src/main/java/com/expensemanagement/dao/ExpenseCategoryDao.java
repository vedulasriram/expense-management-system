package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.ExpenseCategory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ExpenseCategoryDao {

    private final DatabaseConfig databaseConfig;

    public ExpenseCategoryDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public ExpenseCategory save(ExpenseCategory category) {
        String sql = "INSERT INTO expense_categories (name, description, is_active) VALUES (?, ?, ?)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, category.getName());
            ps.setString(2, category.getDescription());
            ps.setBoolean(3, category.isActive());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    category.setId(keys.getLong(1));
                }
            }
            return category;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while saving expense category", e);
        }
    }

    public Optional<ExpenseCategory> findById(Long id) {
        String sql = "SELECT id, name, description, is_active, created_at FROM expense_categories WHERE id = ?";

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
            throw new RuntimeException("Database error while finding category by id", e);
        }
    }

    public List<ExpenseCategory> findAllActive() {
        String sql = "SELECT id, name, description, is_active, created_at "
                   + "FROM expense_categories WHERE is_active = TRUE ORDER BY id";

        List<ExpenseCategory> categories = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                categories.add(mapRow(rs));
            }
            return categories;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing categories", e);
        }
    }

    private ExpenseCategory mapRow(ResultSet rs) throws SQLException {
        ExpenseCategory c = new ExpenseCategory();
        c.setId(rs.getLong("id"));
        c.setName(rs.getString("name"));
        c.setDescription(rs.getString("description"));
        c.setActive(rs.getBoolean("is_active"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            c.setCreatedAt(ts.toLocalDateTime());
        }
        return c;
    }

}