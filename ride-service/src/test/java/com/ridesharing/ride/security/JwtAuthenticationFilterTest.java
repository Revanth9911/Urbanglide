package com.ridesharing.ride.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class JwtAuthenticationFilterTest {

	private static final SecretKey KEY = Keys.hmacShaKeyFor(
			"rideSharingSecretKeyForJwtAuthentication2026Secure".getBytes(StandardCharsets.UTF_8));

	private JwtAuthenticationFilter filter;

	@BeforeEach
	void setUp() {
		filter = new JwtAuthenticationFilter(new JwtService());
		SecurityContextHolder.clearContext();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("Should normalize ROLE_ prefix and skip authentication when role claim is blank")
	void handlesRoleFormattingAndBlankRoles() throws Exception {
		String driverToken = Jwts.builder()
				.subject("driver@example.com")
				.claim("role", "ROLE_DRIVER")
				.expiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(KEY)
				.compact();

		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("Authorization", "Bearer " + driverToken);
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = mock(FilterChain.class);

		filter.doFilter(request, response, chain);
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		assertThat(auth).isNotNull();
		assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_DRIVER");
		verify(chain).doFilter(request, response);

		SecurityContextHolder.clearContext();
		String noRoleToken = Jwts.builder()
				.subject("norole@example.com")
				.expiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(KEY)
				.compact();
		MockHttpServletRequest req2 = new MockHttpServletRequest();
		req2.addHeader("Authorization", "Bearer " + noRoleToken);
		filter.doFilter(req2, response, mock(FilterChain.class));
		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
	}
}
