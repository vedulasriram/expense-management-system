package com.expensemanagement.model;

public enum ExpenseStatus {
    PENDING,
    APPROVED,
    REJECTED,
    WITHDRAWN;

    public boolean canTransitionTo(ExpenseStatus target) {
        if (this == PENDING) {
            return target == APPROVED || target == REJECTED || target == WITHDRAWN;
        }
        return false;
    }
}