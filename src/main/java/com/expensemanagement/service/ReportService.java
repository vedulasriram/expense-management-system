package com.expensemanagement.service;

import com.expensemanagement.config.DatabaseConfig;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ReportService {

    private final DatabaseConfig databaseConfig;
    private final ExecutorService executorService;

    public ReportService(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
        this.executorService = Executors.newFixedThreadPool(2);
    }

    public Map<String, Object> getExpenseSummaryAsync() {
        return executeFuture(() -> {
            String sql = "SELECT status, COUNT(*) AS cnt, COALESCE(SUM(amount), 0) AS total "
                       + "FROM expenses GROUP BY status";
            Map<String, Object> summary = new LinkedHashMap<>();
            BigDecimal grandTotal = BigDecimal.ZERO;
            long totalCount = 0;

            try (Connection conn = databaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    String status = rs.getString("status");
                    long count = rs.getLong("cnt");
                    BigDecimal total = rs.getBigDecimal("total");
                    Map<String, Object> statusRow = new LinkedHashMap<>();
                    statusRow.put("count", count);
                    statusRow.put("totalAmount", total);
                    summary.put(status, statusRow);
                    totalCount += count;
                    grandTotal = grandTotal.add(total);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Database error while generating expense summary", e);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("totalClaims", totalCount);
            result.put("totalAmount", grandTotal);
            result.put("byStatus", summary);
            return result;
        });
    }

    public List<Object> getDepartmentReportAsync() {
        return executeFuture(() -> {
            String sql = "SELECT COALESCE(d.name, 'Unassigned') AS department_name, "
                       + "COUNT(e.id) AS claim_count, COALESCE(SUM(e.amount), 0) AS total_amount "
                       + "FROM expenses e "
                       + "JOIN users u ON e.employee_id = u.id "
                       + "LEFT JOIN departments d ON u.department_id = d.id "
                       + "GROUP BY d.name ORDER BY total_amount DESC";
            List<Object> rows = new ArrayList<>();
            try (Connection conn = databaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("department", rs.getString("department_name"));
                    row.put("claimCount", rs.getLong("claim_count"));
                    row.put("totalAmount", rs.getBigDecimal("total_amount"));
                    rows.add(row);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Database error while generating department report", e);
            }
            return rows;
        });
    }

    public List<Object> getCategoryReportAsync() {
        return executeFuture(() -> {
            String sql = "SELECT c.name AS category_name, "
                       + "COUNT(e.id) AS claim_count, COALESCE(SUM(e.amount), 0) AS total_amount "
                       + "FROM expenses e "
                       + "JOIN expense_categories c ON e.category_id = c.id "
                       + "GROUP BY c.name ORDER BY total_amount DESC";
            List<Object> rows = new ArrayList<>();
            try (Connection conn = databaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("category", rs.getString("category_name"));
                    row.put("claimCount", rs.getLong("claim_count"));
                    row.put("totalAmount", rs.getBigDecimal("total_amount"));
                    rows.add(row);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Database error while generating category report", e);
            }
            return rows;
        });
    }

    private <T> T executeFuture(Callable<T> task) {
        Future<T> future = executorService.submit(task);
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Report generation interrupted", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("Report generation failed", e.getCause());
        }
    }

    public void shutdown() {
        executorService.shutdown();
    }

}