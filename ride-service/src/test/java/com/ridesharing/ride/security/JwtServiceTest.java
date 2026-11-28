package com.ridesharing.ride.security;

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
	@DisplayName("Should validate token with expiration and extract email")
	void validatesActiveToken() {
		String token = Jwts.builder()
				.subject("driver@urbanglide.com")
				.claim("role", "DRIVER")
				.expiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(KEY)
				.compact();

		assertThat(jwtService.isTokenValid(token)).isTrue();
		assertThat(jwtService.extractEmail(token)).isEqualTo("driver@urbanglide.com");
	}

	@Test
	@DisplayName("Should reject token without expiration, expired token, or invalid signature")
	void rejectsInvalidTokens() {
		String noExpiration = Jwts.builder().subject("user@urbanglide.com").signWith(KEY).compact();
		String expired = Jwts.builder()
				.subject("user@urbanglide.com")
				.expiration(new Date(System.currentTimeMillis() - 10_000))
				.signWith(KEY)
				.compact();

		assertThat(jwtService.isTokenValid(noExpiration)).isFalse();
		assertThat(jwtService.isTokenValid(expired)).isFalse();
		assertThat(jwtService.isTokenValid("invalid.jwt")).isFalse();
	}
}
