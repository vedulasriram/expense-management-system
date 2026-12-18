package com.expensemanagement.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ReimbursementPolicy {

    private Long id;
    private Long categoryId;
    private BigDecimal maxAmount;
    private BigDecimal receiptRequiredAbove;
    private int maxDaysOld;
    private boolean active;
    private LocalDateTime updatedAt;

    public ReimbursementPolicy() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public BigDecimal getMaxAmount() {
        return maxAmount;
    }

    public void setMaxAmount(BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
    }

    public BigDecimal getReceiptRequiredAbove() {
        return receiptRequiredAbove;
    }

    public void setReceiptRequiredAbove(BigDecimal receiptRequiredAbove) {
        this.receiptRequiredAbove = receiptRequiredAbove;
    }

    public int getMaxDaysOld() {
        return maxDaysOld;
    }

    public void setMaxDaysOld(int maxDaysOld) {
        this.maxDaysOld = maxDaysOld;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

}