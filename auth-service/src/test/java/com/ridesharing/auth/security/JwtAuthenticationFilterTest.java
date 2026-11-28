package com.ridesharing.auth.security;

import com.ridesharing.auth.service.JWTService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class JwtAuthenticationFilterTest {

	private JWTService jwtService;
	private JwtAuthenticationFilter filter;

	@BeforeEach
	void setUp() {
		jwtService = new JWTService();
		filter = new JwtAuthenticationFilter(jwtService);
		SecurityContextHolder.clearContext();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("Should populate SecurityContext when valid Bearer token is provided")
	void setsAuthenticationForValidToken() throws Exception {
		String token = jwtService.generateToken("driver@example.com", "DRIVER");
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("Authorization", "Bearer " + token);
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = mock(FilterChain.class);

		filter.doFilter(request, response, chain);

		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		assertThat(auth).isNotNull();
		assertThat(auth.getName()).isEqualTo("driver@example.com");
		assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_DRIVER");
		verify(chain).doFilter(request, response);
	}

	@Test
	@DisplayName("Should leave SecurityContext empty when Authorization header is absent or invalid")
	void skipsAuthenticationForMissingOrInvalidToken() throws Exception {
		MockHttpServletRequest noHeader = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = mock(FilterChain.class);

		filter.doFilter(noHeader, response, chain);
		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
		verify(chain).doFilter(noHeader, response);

		MockHttpServletRequest badToken = new MockHttpServletRequest();
		badToken.addHeader("Authorization", "Bearer invalid.jwt.token");
		FilterChain chain2 = mock(FilterChain.class);

		filter.doFilter(badToken, response, chain2);
		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
		verify(chain2).doFilter(badToken, response);
	}
}
