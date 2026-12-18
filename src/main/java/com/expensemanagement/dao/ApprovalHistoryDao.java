package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.ApprovalHistory;
import com.expensemanagement.model.ExpenseStatus;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ApprovalHistoryDao {

    private final DatabaseConfig databaseConfig;

    public ApprovalHistoryDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public ApprovalHistory save(Connection conn, ApprovalHistory history) throws SQLException {
        String sql = "INSERT INTO approval_history (expense_id, action_by, from_status, to_status, comment) "
                   + "VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, history.getExpenseId());
            ps.setLong(2, history.getActionBy());

            if (history.getFromStatus() != null) {
                ps.setString(3, history.getFromStatus().name());
            } else {
                ps.setNull(3, Types.VARCHAR);
            }

            ps.setString(4, history.getToStatus().name());
            ps.setString(5, history.getComment());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    history.setId(keys.getLong(1));
                }
            }
            return history;
        }
    }

    public List<ApprovalHistory> findByExpenseId(Long expenseId) {
        String sql = "SELECT id, expense_id, action_by, from_status, to_status, comment, action_at "
                   + "FROM approval_history WHERE expense_id = ? ORDER BY action_at ASC";

        List<ApprovalHistory> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, expenseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while fetching approval history", e);
        }
    }

    private ApprovalHistory mapRow(ResultSet rs) throws SQLException {
        ApprovalHistory h = new ApprovalHistory();
        h.setId(rs.getLong("id"));
        h.setExpenseId(rs.getLong("expense_id"));
        h.setActionBy(rs.getLong("action_by"));

        String fromStatus = rs.getString("from_status");
        h.setFromStatus(fromStatus != null ? ExpenseStatus.valueOf(fromStatus) : null);
        h.setToStatus(ExpenseStatus.valueOf(rs.getString("to_status")));
        h.setComment(rs.getString("comment"));

        Timestamp ts = rs.getTimestamp("action_at");
        if (ts != null) {
            h.setActionAt(ts.toLocalDateTime());
        }
        return h;
    }

}