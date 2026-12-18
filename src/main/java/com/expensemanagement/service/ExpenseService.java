package com.expensemanagement.service;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.dao.ApprovalHistoryDao;
import com.expensemanagement.dao.ExpenseCategoryDao;
import com.expensemanagement.dao.ExpenseDao;
import com.expensemanagement.dao.PolicyDao;
import com.expensemanagement.dao.UserDao;
import com.expensemanagement.model.ApprovalHistory;
import com.expensemanagement.model.Expense;
import com.expensemanagement.model.ExpenseCategory;
import com.expensemanagement.model.ExpenseStatus;
import com.expensemanagement.model.ReimbursementPolicy;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class ExpenseService {

    private final DatabaseConfig databaseConfig;
    private final ExpenseDao expenseDao;
    private final ApprovalHistoryDao approvalHistoryDao;
    private final ExpenseCategoryDao categoryDao;
    private final PolicyDao policyDao;
    private final UserDao userDao;
    private final NotificationService notificationService;

    public ExpenseService(DatabaseConfig databaseConfig,
                          ExpenseDao expenseDao,
                          ApprovalHistoryDao approvalHistoryDao,
                          ExpenseCategoryDao categoryDao,
                          PolicyDao policyDao,
                          UserDao userDao,
                          NotificationService notificationService) {
        this.databaseConfig = databaseConfig;
        this.expenseDao = expenseDao;
        this.approvalHistoryDao = approvalHistoryDao;
        this.categoryDao = categoryDao;
        this.policyDao = policyDao;
        this.userDao = userDao;
        this.notificationService = notificationService;
    }

    public Expense submitExpense(Long employeeId, Long categoryId, BigDecimal amount,
                                 LocalDate expenseDate, String description, String businessPurpose) {
        if (categoryId == null || amount == null || expenseDate == null
                || description == null || description.isBlank()
                || businessPurpose == null || businessPurpose.isBlank()) {
            throw new IllegalArgumentException(
                    "categoryId, amount, expenseDate, description, and businessPurpose are required");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Expense amount must be greater than zero");
        }
        if (expenseDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Expense date cannot be in the future");
        }

        User employee = userDao.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));

        ExpenseCategory category = categoryDao.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("Expense category not found"));
        if (!category.isActive()) {
            throw new IllegalArgumentException("Selected expense category is inactive");
        }

        ReimbursementPolicy policy = policyDao.findByCategoryId(categoryId).orElse(null);
        if (policy != null && policy.isActive()) {
            if (amount.compareTo(policy.getMaxAmount()) > 0) {
                throw new IllegalStateException("Policy violation: amount exceeds max limit of " + policy.getMaxAmount());
            }
            long daysOld = ChronoUnit.DAYS.between(expenseDate, LocalDate.now());
            if (daysOld > policy.getMaxDaysOld()) {
                throw new IllegalStateException("Policy violation: expense is older than " + policy.getMaxDaysOld() + " days");
            }
        }

        Expense expense = new Expense();
        expense.setEmployeeId(employeeId);
        expense.setCategoryId(categoryId);
        expense.setAmount(amount);
        expense.setExpenseDate(expenseDate);
        expense.setDescription(description.trim());
        expense.setBusinessPurpose(businessPurpose.trim());
        expense.setStatus(ExpenseStatus.PENDING);
        expense.setVersion(0);

        Expense savedExpense = persistNewExpenseTransaction(expense, employeeId);

        // Trigger async notification ONLY AFTER transaction commits
        if (employee.getManagerId() != null) {
            String msg = "New expense #" + savedExpense.getId()
                    + " submitted by " + employee.getFullName()
                    + " for amount " + savedExpense.getAmount();
            notificationService.notifyAsync(employee.getManagerId(), savedExpense.getId(), msg);
        }

        return savedExpense;
    }

    private Expense persistNewExpenseTransaction(Expense expense, Long actorId) {
        try (Connection conn = databaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Expense saved = expenseDao.save(conn, expense);

                ApprovalHistory history = new ApprovalHistory();
                history.setExpenseId(saved.getId());
                history.setActionBy(actorId);
                history.setFromStatus(null);
                history.setToStatus(ExpenseStatus.PENDING);
                history.setComment("Expense submitted");
                approvalHistoryDao.save(conn, history);

                conn.commit();
                return saved;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database transaction failed while submitting expense", e);
        }
    }

    public List<Expense> listMyExpenses(Long employeeId) {
        return expenseDao.findByEmployeeId(employeeId);
    }

    public List<ExpenseCategory> listCategories() {
        return categoryDao.findAllActive();
    }

    public Expense getExpenseAuthorized(Long expenseId, Long requesterId, Role requesterRole) {
        Expense expense = expenseDao.findById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Expense not found"));

        if (requesterRole == Role.ADMIN || expense.getEmployeeId().equals(requesterId)) {
            return expense;
        }
        if (requesterRole == Role.MANAGER) {
            User owner = userDao.findById(expense.getEmployeeId())
                    .orElseThrow(() -> new SecurityException("Access denied"));
            User manager = userDao.findById(requesterId)
                    .orElseThrow(() -> new SecurityException("Access denied"));

            boolean assignedManager = requesterId.equals(owner.getManagerId());
            boolean sameDept = owner.getDepartmentId() != null
                    && owner.getDepartmentId().equals(manager.getDepartmentId());

            if (assignedManager && sameDept) {
                return expense;
            }
        }
        throw new SecurityException("Access denied: you are not authorized to view this expense");
    }

    public Expense withdrawExpense(Long expenseId, Long employeeId) {
        Expense updated;
        try (Connection conn = databaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Expense expense = expenseDao.findById(conn, expenseId)
                        .orElseThrow(() -> new IllegalArgumentException("Expense not found"));

                if (!expense.getEmployeeId().equals(employeeId)) {
                    throw new SecurityException("Access denied: you can only withdraw your own expenses");
                }
                if (!expense.getStatus().canTransitionTo(ExpenseStatus.WITHDRAWN)) {
                    throw new IllegalStateException("Only PENDING expenses can be withdrawn");
                }

                boolean ok = expenseDao.updateStatusWithVersion(conn, expenseId, ExpenseStatus.WITHDRAWN, expense.getVersion());
                if (!ok) {
                    throw new IllegalStateException("Expense was modified concurrently. Please retry.");
                }

                ApprovalHistory history = new ApprovalHistory();
                history.setExpenseId(expenseId);
                history.setActionBy(employeeId);
                history.setFromStatus(expense.getStatus());
                history.setToStatus(ExpenseStatus.WITHDRAWN);
                history.setComment("Withdrawn by employee");
                approvalHistoryDao.save(conn, history);

                expense.setStatus(ExpenseStatus.WITHDRAWN);
                expense.setVersion(expense.getVersion() + 1);
                conn.commit();
                updated = expense;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database transaction failed while withdrawing expense", e);
        }
        return updated;
    }

    public List<ApprovalHistory> getHistory(Long expenseId, Long requesterId, Role requesterRole) {
        getExpenseAuthorized(expenseId, requesterId, requesterRole);
        return approvalHistoryDao.findByExpenseId(expenseId);
    }

}