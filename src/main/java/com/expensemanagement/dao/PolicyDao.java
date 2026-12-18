package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.ReimbursementPolicy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PolicyDao {

    private final DatabaseConfig databaseConfig;

    public PolicyDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public ReimbursementPolicy upsert(ReimbursementPolicy policy) {
        String sql = "INSERT INTO reimbursement_policies "
                   + "(category_id, max_amount, receipt_required_above, max_days_old, is_active) "
                   + "VALUES (?, ?, ?, ?, ?) "
                   + "ON DUPLICATE KEY UPDATE "
                   + "max_amount = VALUES(max_amount), "
                   + "receipt_required_above = VALUES(receipt_required_above), "
                   + "max_days_old = VALUES(max_days_old), "
                   + "is_active = VALUES(is_active)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, policy.getCategoryId());
            ps.setBigDecimal(2, policy.getMaxAmount());
            ps.setBigDecimal(3, policy.getReceiptRequiredAbove());
            ps.setInt(4, policy.getMaxDaysOld());
            ps.setBoolean(5, policy.isActive());
            ps.executeUpdate();

            return findByCategoryId(policy.getCategoryId()).orElse(policy);

        } catch (SQLException e) {
            throw new RuntimeException("Database error while saving reimbursement policy", e);
        }
    }

    public Optional<ReimbursementPolicy> findByCategoryId(Long categoryId) {
        String sql = "SELECT id, category_id, max_amount, receipt_required_above, max_days_old, is_active, updated_at "
                   + "FROM reimbursement_policies WHERE category_id = ?";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new RuntimeException("Database error while finding policy by category", e);
        }
    }

    public List<ReimbursementPolicy> findAll() {
        String sql = "SELECT id, category_id, max_amount, receipt_required_above, max_days_old, is_active, updated_at "
                   + "FROM reimbursement_policies ORDER BY category_id";

        List<ReimbursementPolicy> policies = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                policies.add(mapRow(rs));
            }
            return policies;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing policies", e);
        }
    }

    private ReimbursementPolicy mapRow(ResultSet rs) throws SQLException {
        ReimbursementPolicy p = new ReimbursementPolicy();
        p.setId(rs.getLong("id"));
        p.setCategoryId(rs.getLong("category_id"));
        p.setMaxAmount(rs.getBigDecimal("max_amount"));
        p.setReceiptRequiredAbove(rs.getBigDecimal("receipt_required_above"));
        p.setMaxDaysOld(rs.getInt("max_days_old"));
        p.setActive(rs.getBoolean("is_active"));
        Timestamp ts = rs.getTimestamp("updated_at");
        if (ts != null) {
            p.setUpdatedAt(ts.toLocalDateTime());
        }
        return p;
    }

}