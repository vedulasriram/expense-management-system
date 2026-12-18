package com.expensemanagement.security;

import com.expensemanagement.model.Role;
import java.util.Arrays;

public class AuthorizationService {

    public void requireRole(Role userRole, Role... allowedRoles) {
        if (userRole == null || allowedRoles == null) {
            throw new SecurityException("Access denied: insufficient permissions");
        }

        boolean allowed = Arrays.asList(allowedRoles).contains(userRole);
        if (!allowed) {
            throw new SecurityException("Access denied: role " + userRole + " is not authorized");
        }
    }

}