package com.ridesharing.user.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

	private static final SecretKey KEY = Keys.hmacShaKeyFor(
			"rideSharingSecretKeyForJwtAuthentication2026Secure".getBytes(StandardCharsets.UTF_8));

	private JwtService jwtService;

	@BeforeEach
	void setUp() {
		jwtService = new JwtService();
	}

	@Test
	@DisplayName("Should validate and parse email and role from signed token")
	void validatesSignedToken() {
		String token = Jwts.builder()
				.subject("passenger@urbanglide.com")
				.claim("role", "PASSENGER")
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(KEY)
				.compact();

		assertThat(jwtService.isTokenValid(token)).isTrue();
		assertThat(jwtService.extractEmail(token)).isEqualTo("passenger@urbanglide.com");
		assertThat(jwtService.extractRole(token)).isEqualTo("PASSENGER");
	}

	@Test
	@DisplayName("Should return false for expired or invalid tokens")
	void rejectsExpiredOrInvalidToken() {
		String expired = Jwts.builder()
				.subject("old@urbanglide.com")
				.claim("role", "DRIVER")
				.expiration(new Date(System.currentTimeMillis() - 10_000))
				.signWith(KEY)
				.compact();

		assertThat(jwtService.isTokenValid(expired)).isFalse();
		assertThat(jwtService.isTokenValid("garbage")).isFalse();
		assertThat(jwtService.isTokenValid(null)).isFalse();
	}
}
