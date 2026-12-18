package com.expensemanagement;

import com.expensemanagement.config.DatabaseConfig;
import com.expensemanagement.dao.ApprovalHistoryDao;
import com.expensemanagement.dao.DepartmentDao;
import com.expensemanagement.dao.ExpenseCategoryDao;
import com.expensemanagement.dao.ExpenseDao;
import com.expensemanagement.dao.NotificationDao;
import com.expensemanagement.dao.PolicyDao;
import com.expensemanagement.dao.ReceiptDao;
import com.expensemanagement.dao.UserDao;
import com.expensemanagement.handler.AdminHandler;
import com.expensemanagement.handler.AuthHandler;
import com.expensemanagement.handler.ExpenseHandler;
import com.expensemanagement.handler.ManagerHandler;
import com.expensemanagement.handler.NotificationHandler;
import com.expensemanagement.handler.ReportHandler;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import com.expensemanagement.security.AuthorizationService;
import com.expensemanagement.security.JwtService;
import com.expensemanagement.security.PasswordHasher;
import com.expensemanagement.security.RequestLoggingFilter;
import com.expensemanagement.service.AdminService;
import com.expensemanagement.service.ApprovalService;
import com.expensemanagement.service.AuthService;
import com.expensemanagement.service.ExpenseService;
import com.expensemanagement.service.NotificationService;
import com.expensemanagement.service.ReceiptService;
import com.expensemanagement.service.ReportService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExpenseManagementApplication {

    private static final Logger log = LoggerFactory.getLogger(ExpenseManagementApplication.class);

    public static void main(String[] args) throws IOException {
        DatabaseConfig databaseConfig = new DatabaseConfig();

        UserDao userDao = new UserDao(databaseConfig);
        DepartmentDao departmentDao = new DepartmentDao(databaseConfig);
        ExpenseCategoryDao categoryDao = new ExpenseCategoryDao(databaseConfig);
        PolicyDao policyDao = new PolicyDao(databaseConfig);
        ExpenseDao expenseDao = new ExpenseDao(databaseConfig);
        ApprovalHistoryDao approvalHistoryDao = new ApprovalHistoryDao(databaseConfig);
        NotificationDao notificationDao = new NotificationDao(databaseConfig);
        ReceiptDao receiptDao = new ReceiptDao(databaseConfig);

        PasswordHasher passwordHasher = new PasswordHasher();
        String jwtSecret = System.getenv().getOrDefault("EMS_JWT_SECRET", "my-super-secret-jwt-key-at-least-32-chars!");
        JwtService jwtService = new JwtService(jwtSecret, 3600_000L);
        AuthorizationService authorizationService = new AuthorizationService();

        NotificationService notificationService = new NotificationService(notificationDao);
        ReportService reportService = new ReportService(databaseConfig);
        AuthService authService = new AuthService(userDao, passwordHasher, jwtService);
        AdminService adminService = new AdminService(userDao, departmentDao, passwordHasher);
        ExpenseService expenseService = new ExpenseService(
                databaseConfig, expenseDao, approvalHistoryDao, categoryDao, policyDao, userDao, notificationService);
        ApprovalService approvalService = new ApprovalService(
                databaseConfig, expenseDao, approvalHistoryDao, userDao, notificationService);
        ReceiptService receiptService = new ReceiptService(receiptDao, expenseService, "receipt_storage");

        AuthHandler authHandler = new AuthHandler(authService, jwtService, authorizationService);
        AdminHandler adminHandler = new AdminHandler(adminService, jwtService, authorizationService);
        ExpenseHandler expenseHandler = new ExpenseHandler(expenseService, receiptService, jwtService);
        ManagerHandler managerHandler = new ManagerHandler(approvalService, jwtService, authorizationService);
        NotificationHandler notificationHandler = new NotificationHandler(notificationService, jwtService);
        ReportHandler reportHandler = new ReportHandler(reportService, jwtService, authorizationService);

        if (userDao.findByEmail("admin@company.com").isEmpty()) {
            User admin = new User();
            admin.setEmployeeCode("EMP-001");
            admin.setFullName("System Admin");
            admin.setEmail("admin@company.com");
            admin.setPasswordHash(passwordHasher.hash("Admin@123"));
            admin.setRole(Role.ADMIN);
            admin.setManagerId(null);
            admin.setDepartmentId(null);
            admin.setActive(true);
            admin.setMustChangePassword(false);
            userDao.save(admin);
            log.info("Seeded default admin: admin@company.com / Admin@123");
        }

        ExecutorService serverExecutor = Executors.newFixedThreadPool(10);
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/api/auth", new RequestLoggingFilter(authHandler));
        server.createContext("/api/admin", new RequestLoggingFilter(adminHandler));
        server.createContext("/api/expenses", new RequestLoggingFilter(expenseHandler));
        server.createContext("/api/manager", new RequestLoggingFilter(managerHandler));
        server.createContext("/api/notifications", new RequestLoggingFilter(notificationHandler));
        server.createContext("/api/reports", new RequestLoggingFilter(reportHandler));
        server.setExecutor(serverExecutor);
        server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down Expense Management Server...");
            server.stop(1);
            serverExecutor.shutdown();
            notificationService.shutdown();
            reportService.shutdown();
        }));

        log.info("Expense Management Server started on http://localhost:8080 (profile={})",
                databaseConfig.getActiveProfile());
    }

}