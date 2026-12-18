package com.expensemanagement.model;

public enum Role {
EMPLOYEE,
MANAGER,
ADMIN;
}
//Why: An enum locks role to only these 3 valid values—matching ENUM('EMPLOYEE', 'MANAGER', 'ADMIN') in MySQL so typos are impossible.