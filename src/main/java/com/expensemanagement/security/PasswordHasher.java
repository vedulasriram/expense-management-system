package com.expensemanagement.security;
import org.mindrot.jbcrypt.BCrypt;
public class PasswordHasher {

	private static final int BCRYPT_COST = 12;
	public String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password must not be blank");
        }
        String salt = BCrypt.gensalt(BCRYPT_COST);
        return BCrypt.hashpw(rawPassword, salt);
    }
	
	
	public boolean verify(String rawPassword, String storedHash) {
        if (rawPassword == null || rawPassword.isBlank()) {
            return false;
        }
        if (storedHash == null || storedHash.isBlank()) {
            return false;
        }
        return BCrypt.checkpw(rawPassword, storedHash);
    }
	
	
	
	
}
