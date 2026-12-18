package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.Notification;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class NotificationDao {

    private final DatabaseConfig databaseConfig;

    public NotificationDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public Notification save(Notification notification) {
        String sql = "INSERT INTO notifications (user_id, expense_id, message, is_read) VALUES (?, ?, ?, ?)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, notification.getUserId());
            if (notification.getExpenseId() != null) {
                ps.setLong(2, notification.getExpenseId());
            } else {
                ps.setNull(2, Types.BIGINT);
            }
            ps.setString(3, notification.getMessage());
            ps.setBoolean(4, notification.isRead());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    notification.setId(keys.getLong(1));
                }
            }
            return notification;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while saving notification", e);
        }
    }

    public List<Notification> findByUserId(Long userId) {
        String sql = "SELECT id, user_id, expense_id, message, is_read, created_at "
                   + "FROM notifications WHERE user_id = ? ORDER BY created_at DESC";

        List<Notification> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while listing notifications", e);
        }
    }

    public boolean markAsRead(Long notificationId, Long userId) {
        String sql = "UPDATE notifications SET is_read = TRUE WHERE id = ? AND user_id = ?";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, notificationId);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while marking notification read", e);
        }
    }

    private Notification mapRow(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setId(rs.getLong("id"));
        n.setUserId(rs.getLong("user_id"));
        n.setExpenseId(rs.getObject("expense_id", Long.class));
        n.setMessage(rs.getString("message"));
        n.setRead(rs.getBoolean("is_read"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            n.setCreatedAt(ts.toLocalDateTime());
        }
        return n;
    }

}