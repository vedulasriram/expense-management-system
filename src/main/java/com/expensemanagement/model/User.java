package com.expensemanagement.model;
import java.time.LocalDateTime;
public class User {
	
	private Long id;
    private String employeeCode;
    private String fullName;
    private String email;
    private String passwordHash;
    private Role role;
    private Long managerId;
    private Long departmentId;
    private boolean active;
    private boolean mustChangePassword;
    private LocalDateTime createdAt;
    
public User() {
	
}

public Long getId() {
	return id;
}

public String getEmployeeCode() {
	return employeeCode;
}

public String getFullName() {
	return fullName;
}

public String getEmail() {
	return email;
}

public String getPasswordHash() {
	return passwordHash;
}

public Role getRole() {
	return role;
}

public Long getManagerId() {
	return managerId;
}

public boolean isActive() {
	return active;
}

public boolean isMustChangePassword() {
	return mustChangePassword;
}

public LocalDateTime getCreatedAt() {
	return createdAt;
}

public Long getDepartmentId() {
    return departmentId;
}

public void setId(Long id) {
	this.id = id;
}

public void setEmployeeCode(String employeeCode) {
	this.employeeCode = employeeCode;
}

public void setFullName(String fullName) {
	this.fullName = fullName;
}

public void setEmail(String email) {
	this.email = email;
}

public void setPasswordHash(String passwordHash) {
	this.passwordHash = passwordHash;
}

public void setRole(Role role) {
	this.role = role;
}

public void setManagerId(Long managerId) {
	this.managerId = managerId;
}

public void setActive(boolean active) {
	this.active = active;
}

public void setMustChangePassword(boolean mustChangePassword) {
	this.mustChangePassword = mustChangePassword;
}

public void setCreatedAt(LocalDateTime createdAt) {
	this.createdAt = createdAt;
}

public void setDepartmentId(Long departmentId) {
    this.departmentId = departmentId;
}
}
