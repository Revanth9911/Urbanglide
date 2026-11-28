package com.ridesharing.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JWTServiceTest {

	private JWTService jwtService;

	@BeforeEach
	void setUp() {
		jwtService = new JWTService();
	}

	@Test
	@DisplayName("Should generate valid JWT containing email subject and role claim")
	void generateTokenAndExtractClaims() {
		String token = jwtService.generateToken("driver@urbanglide.com", "DRIVER");

		assertThat(token).isNotBlank();
		assertThat(jwtService.isTokenValid(token)).isTrue();
		assertThat(jwtService.extractEmail(token)).isEqualTo("driver@urbanglide.com");

		Claims claims = jwtService.extractClaims(token);
		assertThat(claims.get("role", String.class)).isEqualTo("DRIVER");
		assertThat(claims.getExpiration()).isAfter(new Date());
	}

	@Test
	@DisplayName("Should reject tampered, malformed, null, and expired tokens")
	void rejectInvalidTokens() {
		String validToken = jwtService.generateToken("user@urbanglide.com", "PASSENGER");
		String tamperedToken = validToken.substring(0, validToken.length() - 4) + "XXXX";

		assertThat(jwtService.isTokenValid(tamperedToken)).isFalse();
		assertThat(jwtService.isTokenValid("not-a-jwt")).isFalse();
		assertThat(jwtService.isTokenValid("")).isFalse();
		assertThat(jwtService.isTokenValid(null)).isFalse();

		SecretKey key = Keys.hmacShaKeyFor(
				"rideSharingSecretKeyForJwtAuthentication2026Secure".getBytes(StandardCharsets.UTF_8));
		String expiredToken = Jwts.builder()
				.subject("expired@urbanglide.com")
				.claim("role", "PASSENGER")
				.issuedAt(new Date(System.currentTimeMillis() - 120_000))
				.expiration(new Date(System.currentTimeMillis() - 60_000))
				.signWith(key)
				.compact();

		assertThat(jwtService.isTokenValid(expiredToken)).isFalse();
		assertThatThrownBy(() -> jwtService.extractClaims(tamperedToken)).isInstanceOf(Exception.class);
	}
}
