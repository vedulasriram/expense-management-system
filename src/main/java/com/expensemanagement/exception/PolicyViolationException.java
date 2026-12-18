package com.expensemanagement.exception;

public class PolicyViolationException extends AppException {

    public PolicyViolationException(String message) {
        super(422, message);
    }

}