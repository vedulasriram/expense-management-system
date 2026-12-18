package com.expensemanagement.security;
import io.jsonwebtoken.Claims;
import com.expensemanagement.model.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;

public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMillis;

    public JwtService(String secret, long expirationMillis) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMillis = expirationMillis;
    }

    public String generateToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMillis);

        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }
    public Claims verifyToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token must not be blank");
        }

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

}
/*
Line-by-Line Explanation:
Date now = new Date(); & Date expiry = ...:

Captures the current timestamp and calculates when the token should expire (now + expirationMillis).

Jwts.builder(): Starts building the JWT string (Header.Payload.Signature).

.subject(String.valueOf(user.getId())):

Sets the standard sub (Subject) claim to the user's ID (converted to String because JWT subjects are always text).

.claim("email", ...) & .claim("role", user.getRole().name()):

Adds custom data inside the token payload. Notice .name() converts the Role enum (e.g., Role.EMPLOYEE) to "EMPLOYEE".

Security rule: We never put passwordHash or sensitive secrets in a JWT because the payload is only Base64-encoded (anyone can decode it), not encrypted.

.issuedAt(now) & .expiration(expiry):

Stamps iat (issued at) and exp (expiration) so JwtService can automatically reject expired tokens later.

.signWith(signingKey):

Signs the header + payload with your HMAC-SHA256 signingKey. If anyone tampers with "role": "EMPLOYEE" -> "ADMIN", the signature won't match.

.compact(): Packs everything into the final xxxxx.yyyyy.zzzzz JWT string.
*/