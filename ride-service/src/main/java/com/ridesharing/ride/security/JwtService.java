package com.ridesharing.ride.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final String SECRET =
            "rideSharingSecretKeyForJwtAuthentication2026Secure";

    private final SecretKey key =
            Keys.hmacShaKeyFor(
                    SECRET.getBytes(StandardCharsets.UTF_8)
            );

    public Claims extractClaims(String token) {

        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(String token) {

        try {

            Claims claims = extractClaims(token);

            Date expiration =
                    claims.getExpiration();

            if (expiration == null) {
                System.out.println(
                        "JWT has no expiration"
                );

                return false;
            }

            boolean valid =
                    expiration.after(new Date());

            System.out.println(
                    "JWT expiration: " +
                    expiration
            );

            System.out.println(
                    "JWT valid: " +
                    valid
            );

            return valid;

        } catch (Exception e) {

            System.out.println(
                    "================================"
            );

            System.out.println(
                    "JWT VALIDATION FAILED"
            );

            System.out.println(
                    "Exception: " +
                    e.getClass().getName()
            );

            System.out.println(
                    "Message: " +
                    e.getMessage()
            );

            System.out.println(
                    "================================"
            );

            return false;
        }
    }

    public String extractEmail(String token) {

        return extractClaims(token)
                .getSubject();
    }
}