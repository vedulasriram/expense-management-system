package com.expensemanagement.model;

import java.time.LocalDateTime;

public class ApprovalHistory {

    private Long id;
    private Long expenseId;
    private Long actionBy;
    private ExpenseStatus fromStatus;
    private ExpenseStatus toStatus;
    private String comment;
    private LocalDateTime actionAt;

    public ApprovalHistory() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getExpenseId() {
        return expenseId;
    }

    public void setExpenseId(Long expenseId) {
        this.expenseId = expenseId;
    }

    public Long getActionBy() {
        return actionBy;
    }

    public void setActionBy(Long actionBy) {
        this.actionBy = actionBy;
    }

    public ExpenseStatus getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(ExpenseStatus fromStatus) {
        this.fromStatus = fromStatus;
    }

    public ExpenseStatus getToStatus() {
        return toStatus;
    }

    public void setToStatus(ExpenseStatus toStatus) {
        this.toStatus = toStatus;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public LocalDateTime getActionAt() {
        return actionAt;
    }

    public void setActionAt(LocalDateTime actionAt) {
        this.actionAt = actionAt;
    }

}