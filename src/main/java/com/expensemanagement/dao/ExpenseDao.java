package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.Expense;
import com.expensemanagement.model.ExpenseStatus;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ExpenseDao {

    private final DatabaseConfig databaseConfig;

    public ExpenseDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public Expense save(Connection conn, Expense expense) throws SQLException {
        String sql = "INSERT INTO expenses (employee_id, category_id, amount, expense_date, "
                   + "description, business_purpose, status, version) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, expense.getEmployeeId());
            ps.setLong(2, expense.getCategoryId());
            ps.setBigDecimal(3, expense.getAmount());
            ps.setDate(4, Date.valueOf(expense.getExpenseDate()));
            ps.setString(5, expense.getDescription());
            ps.setString(6, expense.getBusinessPurpose());
            ps.setString(7, expense.getStatus().name());
            ps.setInt(8, expense.getVersion());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    expense.setId(keys.getLong(1));
                }
            }
            return expense;
        }
    }

    public Optional<Expense> findById(Long id) {
        String sql = "SELECT id, employee_id, category_id, amount, expense_date, "
                   + "description, business_purpose, status, version, created_at, updated_at "
                   + "FROM expenses WHERE id = ?";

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
            throw new RuntimeException("Database error while finding expense by id", e);
        }
    }

    public Optional<Expense> findById(Connection conn, Long id) throws SQLException {
        String sql = "SELECT id, employee_id, category_id, amount, expense_date, "
                   + "description, business_purpose, status, version, created_at, updated_at "
                   + "FROM expenses WHERE id = ? FOR UPDATE";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Expense> findByEmployeeId(Long employeeId) {
        String sql = "SELECT id, employee_id, category_id, amount, expense_date, "
                   + "description, business_purpose, status, version, created_at, updated_at "
                   + "FROM expenses WHERE employee_id = ? ORDER BY created_at DESC";

        List<Expense> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing employee expenses", e);
        }
    }

    public List<Expense> findPendingForManager(Long managerId) {
        String sql = "SELECT e.id, e.employee_id, e.category_id, e.amount, e.expense_date, "
                   + "e.description, e.business_purpose, e.status, e.version, e.created_at, e.updated_at "
                   + "FROM expenses e "
                   + "JOIN users u ON e.employee_id = u.id "
                   + "WHERE u.manager_id = ? AND e.status = 'PENDING' "
                   + "ORDER BY e.created_at ASC";

        List<Expense> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, managerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing pending manager expenses", e);
        }
    }

    public List<Expense> findAll() {
        String sql = "SELECT id, employee_id, category_id, amount, expense_date, "
                   + "description, business_purpose, status, version, created_at, updated_at "
                   + "FROM expenses ORDER BY created_at DESC";

        List<Expense> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing all expenses", e);
        }
    }

    public boolean updateStatusWithVersion(Connection conn, Long expenseId,
                                           ExpenseStatus newStatus, int expectedVersion) throws SQLException {
        String sql = "UPDATE expenses SET status = ?, version = version + 1 "
                   + "WHERE id = ? AND version = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newStatus.name());
            ps.setLong(2, expenseId);
            ps.setInt(3, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    private Expense mapRow(ResultSet rs) throws SQLException {
        Expense e = new Expense();
        e.setId(rs.getLong("id"));
        e.setEmployeeId(rs.getLong("employee_id"));
        e.setCategoryId(rs.getLong("category_id"));
        e.setAmount(rs.getBigDecimal("amount"));
        e.setExpenseDate(rs.getDate("expense_date").toLocalDate());
        e.setDescription(rs.getString("description"));
        e.setBusinessPurpose(rs.getString("business_purpose"));
        e.setStatus(ExpenseStatus.valueOf(rs.getString("status")));
        e.setVersion(rs.getInt("version"));

        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) {
            e.setCreatedAt(createdTs.toLocalDateTime());
        }
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        if (updatedTs != null) {
            e.setUpdatedAt(updatedTs.toLocalDateTime());
        }
        return e;
    }

}