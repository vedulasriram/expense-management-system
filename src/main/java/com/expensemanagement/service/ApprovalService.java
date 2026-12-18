package com.expensemanagement.service;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.dao.ApprovalHistoryDao;
import com.expensemanagement.dao.ExpenseDao;
import com.expensemanagement.dao.UserDao;
import com.expensemanagement.model.ApprovalHistory;
import com.expensemanagement.model.Expense;
import com.expensemanagement.model.ExpenseStatus;
import com.expensemanagement.model.User;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class ApprovalService {

    private final DatabaseConfig databaseConfig;
    private final ExpenseDao expenseDao;
    private final ApprovalHistoryDao approvalHistoryDao;
    private final UserDao userDao;
    private final NotificationService notificationService;

    public ApprovalService(DatabaseConfig databaseConfig,
                           ExpenseDao expenseDao,
                           ApprovalHistoryDao approvalHistoryDao,
                           UserDao userDao,
                           NotificationService notificationService) {
        this.databaseConfig = databaseConfig;
        this.expenseDao = expenseDao;
        this.approvalHistoryDao = approvalHistoryDao;
        this.userDao = userDao;
        this.notificationService = notificationService;
    }

    public List<Expense> listPendingForManager(Long managerId) {
        return expenseDao.findPendingForManager(managerId);
    }

    public Expense approveExpense(Long expenseId, Long managerId, String comment) {
        return processDecision(expenseId, managerId, ExpenseStatus.APPROVED, comment);
    }

    public Expense rejectExpense(Long expenseId, Long managerId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Rejection comment is mandatory");
        }
        return processDecision(expenseId, managerId, ExpenseStatus.REJECTED, comment.trim());
    }

    private Expense processDecision(Long expenseId, Long managerId, ExpenseStatus targetStatus, String comment) {
        Expense decidedExpense;
        Long employeeId;

        try (Connection conn = databaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Expense expense = expenseDao.findById(conn, expenseId)
                        .orElseThrow(() -> new IllegalArgumentException("Expense not found"));

                if (expense.getEmployeeId().equals(managerId)) {
                    throw new SecurityException("Access denied: you cannot approve or reject your own expense");
                }

                User owner = userDao.findById(expense.getEmployeeId())
                        .orElseThrow(() -> new SecurityException("Expense owner not found"));
                User manager = userDao.findById(managerId)
                        .orElseThrow(() -> new SecurityException("Manager not found"));

                if (!managerId.equals(owner.getManagerId())) {
                    throw new SecurityException("Access denied: employee is not assigned to you");
                }
                if (owner.getDepartmentId() == null || !owner.getDepartmentId().equals(manager.getDepartmentId())) {
                    throw new SecurityException("Access denied: cross-department approval is not allowed");
                }

                if (!expense.getStatus().canTransitionTo(targetStatus)) {
                    throw new IllegalStateException(
                            "Cannot transition expense from " + expense.getStatus() + " to " + targetStatus);
                }

                boolean updated = expenseDao.updateStatusWithVersion(conn, expenseId, targetStatus, expense.getVersion());
                if (!updated) {
                    throw new IllegalStateException("Expense was already updated concurrently. Please refresh.");
                }

                ApprovalHistory history = new ApprovalHistory();
                history.setExpenseId(expenseId);
                history.setActionBy(managerId);
                history.setFromStatus(expense.getStatus());
                history.setToStatus(targetStatus);
                history.setComment(comment != null ? comment.trim() : null);
                approvalHistoryDao.save(conn, history);

                expense.setStatus(targetStatus);
                expense.setVersion(expense.getVersion() + 1);
                employeeId = owner.getId();

                conn.commit();
                decidedExpense = expense;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database transaction failed while processing decision", e);
        }

        // Trigger async notification ONLY AFTER transaction commits
        String msg = "Your expense #" + decidedExpense.getId()
                + " was " + targetStatus.name()
                + (comment != null && !comment.isBlank() ? ". Comment: " + comment : "");
        notificationService.notifyAsync(employeeId, decidedExpense.getId(), msg);

        return decidedExpense;
    }

}