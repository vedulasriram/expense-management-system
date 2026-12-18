package com.expensemanagement.service;

import com.expensemanagement.dao.DepartmentDao;
import com.expensemanagement.dao.UserDao;
import com.expensemanagement.model.Department;
import com.expensemanagement.model.Role;
import com.expensemanagement.model.User;
import com.expensemanagement.security.PasswordHasher;
import java.util.List;

public class AdminService {

    private final UserDao userDao;
    private final DepartmentDao departmentDao;
    private final PasswordHasher passwordHasher;

    public AdminService(UserDao userDao, DepartmentDao departmentDao, PasswordHasher passwordHasher) {
        this.userDao = userDao;
        this.departmentDao = departmentDao;
        this.passwordHasher = passwordHasher;
    }

    public Department createDepartment(String name, String description) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Department name is required");
        }
        Department dept = new Department();
        dept.setName(name.trim());
        dept.setDescription(description != null ? description.trim() : null);
        dept.setActive(true);
        return departmentDao.save(dept);
    }

    public List<Department> listDepartments() {
        return departmentDao.findAll();
    }

    public User createUser(String employeeCode, String fullName, String email,
                           String tempPassword, Role role, Long managerId, Long departmentId) {
        if (employeeCode == null || employeeCode.isBlank()
                || fullName == null || fullName.isBlank()
                || email == null || email.isBlank()
                || tempPassword == null || tempPassword.isBlank()
                || role == null) {
            throw new IllegalArgumentException("employeeCode, fullName, email, password, and role are required");
        }

        if (userDao.findByEmail(email.trim()).isPresent()) {
            throw new IllegalArgumentException("A user with this email already exists");
        }

        if (departmentId != null && departmentDao.findById(departmentId).isEmpty()) {
            throw new IllegalArgumentException("Department not found with id: " + departmentId);
        }

        if (managerId != null) {
            User manager = userDao.findById(managerId)
                    .orElseThrow(() -> new IllegalArgumentException("Manager not found with id: " + managerId));
            if (manager.getRole() != Role.MANAGER && manager.getRole() != Role.ADMIN) {
                throw new IllegalArgumentException("Assigned manager must have MANAGER or ADMIN role");
            }
            if (departmentId != null && manager.getDepartmentId() != null
                    && !departmentId.equals(manager.getDepartmentId())) {
                throw new IllegalArgumentException("Employee and manager must belong to the same department");
            }
        }

        User user = new User();
        user.setEmployeeCode(employeeCode.trim());
        user.setFullName(fullName.trim());
        user.setEmail(email.trim());
        user.setPasswordHash(passwordHasher.hash(tempPassword));
        user.setRole(role);
        user.setManagerId(managerId);
        user.setDepartmentId(departmentId);
        user.setActive(true);
        user.setMustChangePassword(true);

        return userDao.save(user);
    }

    public List<User> listUsers() {
        return userDao.findAll();
    }

}