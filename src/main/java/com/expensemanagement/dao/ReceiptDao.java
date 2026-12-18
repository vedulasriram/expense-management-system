package com.expensemanagement.dao;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.model.Receipt;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ReceiptDao {

    private final DatabaseConfig databaseConfig;

    public ReceiptDao(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public Receipt save(Receipt receipt) {
        String sql = "INSERT INTO receipts (expense_id, original_filename, storage_key, "
                   + "content_type, file_size_bytes) VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, receipt.getExpenseId());
            ps.setString(2, receipt.getOriginalFilename());
            ps.setString(3, receipt.getStorageKey());
            ps.setString(4, receipt.getContentType());
            ps.setLong(5, receipt.getFileSizeBytes());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    receipt.setId(keys.getLong(1));
                }
            }
            return receipt;

        } catch (SQLException e) {
            throw new RuntimeException("Database error while saving receipt metadata", e);
        }
    }

    public Optional<Receipt> findByIdAndExpenseId(Long receiptId, Long expenseId) {
        String sql = "SELECT id, expense_id, original_filename, storage_key, content_type, "
                   + "file_size_bytes, uploaded_at FROM receipts WHERE id = ? AND expense_id = ?";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, receiptId);
            ps.setLong(2, expenseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new RuntimeException("Database error while finding receipt", e);
        }
    }

    public List<Receipt> findByExpenseId(Long expenseId) {
        String sql = "SELECT id, expense_id, original_filename, storage_key, content_type, "
                   + "file_size_bytes, uploaded_at FROM receipts WHERE expense_id = ? ORDER BY uploaded_at ASC";

        List<Receipt> list = new ArrayList<>();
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
            throw new RuntimeException("Database error while listing receipts", e);
        }
    }

    private Receipt mapRow(ResultSet rs) throws SQLException {
        Receipt r = new Receipt();
        r.setId(rs.getLong("id"));
        r.setExpenseId(rs.getLong("expense_id"));
        r.setOriginalFilename(rs.getString("original_filename"));
        r.setStorageKey(rs.getString("storage_key"));
        r.setContentType(rs.getString("content_type"));
        r.setFileSizeBytes(rs.getLong("file_size_bytes"));
        Timestamp ts = rs.getTimestamp("uploaded_at");
        if (ts != null) {
            r.setUploadedAt(ts.toLocalDateTime());
        }
        return r;
    }

}