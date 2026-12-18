package com.expensemanagement;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.dao.ExpenseCategoryDao;
import com.expensemanagement.dao.PolicyDao;
import com.expensemanagement.dao.UserDao;
import com.expensemanagement.model.ExpenseCategory;
import com.expensemanagement.model.ReimbursementPolicy;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DatabaseIntegrationTest {

    private static DatabaseConfig databaseConfig;
    private static UserDao userDao;
    private static ExpenseCategoryDao categoryDao;
    private static PolicyDao policyDao;

    @BeforeAll
    static void setUp() {
        databaseConfig = new DatabaseConfig();
        userDao = new UserDao(databaseConfig);
        categoryDao = new ExpenseCategoryDao(databaseConfig);
        policyDao = new PolicyDao(databaseConfig);
    }

    @Test
    void shouldConnectToMySqlDatabase() throws SQLException {
        try (Connection conn = databaseConfig.getConnection()) {
            assertTrue(conn.isValid(2));
        }
    }

    @Test
    void shouldReadSeededAdminUserFromMySql() {
        Optional<User> adminOpt = userDao.findByEmail("admin@company.com");
        assertTrue(adminOpt.isPresent());
        assertEquals(Role.ADMIN, adminOpt.get().getRole());
        assertTrue(adminOpt.get().isActive());
    }

    @Test
    void shouldReadSeededCategoriesAndPoliciesFromMySql() {
        List<ExpenseCategory> categories = categoryDao.findAllActive();
        List<ReimbursementPolicy> policies = policyDao.findAll();

        assertTrue(categories.size() >= 8);
        assertTrue(policies.size() >= 8);
    }

    @Test
    void shouldRollbackUncommittedDepartmentInsert() throws SQLException {
        String tempDeptName = "__INTEGRATION_TEST_DEPT__";

        try (Connection conn = databaseConfig.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement insertPs = conn.prepareStatement(
                    "INSERT INTO departments (name, description, is_active) VALUES (?, ?, TRUE)")) {
                insertPs.setString(1, tempDeptName);
                insertPs.setString(2, "Temporary rollback verification row");
                insertPs.executeUpdate();
            }

            // Visible inside the same uncommitted transaction
            try (PreparedStatement checkPs = conn.prepareStatement(
                    "SELECT COUNT(*) FROM departments WHERE name = ?")) {
                checkPs.setString(1, tempDeptName);
                try (ResultSet rs = checkPs.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals(1, rs.getInt(1));
                }
            }

            conn.rollback();
            conn.setAutoCommit(true);
        }

        // Gone after rollback — database stays completely clean
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement checkPs = conn.prepareStatement(
                     "SELECT COUNT(*) FROM departments WHERE name = ?")) {
            checkPs.setString(1, tempDeptName);
            try (ResultSet rs = checkPs.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0, rs.getInt(1));
                assertFalse(rs.getInt(1) > 0);
            }
        }
    }

}