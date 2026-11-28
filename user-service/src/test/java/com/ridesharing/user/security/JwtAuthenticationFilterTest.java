package com.ridesharing.user.security;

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
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

	private JwtService jwtService;
	private JwtAuthenticationFilter filter;

	@BeforeEach
	void setUp() {
		jwtService = mock(JwtService.class);
		filter = new JwtAuthenticationFilter(jwtService);
		SecurityContextHolder.clearContext();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("Should authenticate request when JwtService confirms valid token")
	void authenticatesValidBearerToken() throws Exception {
		when(jwtService.isTokenValid("good-token")).thenReturn(true);
		when(jwtService.extractEmail("good-token")).thenReturn("bob@example.com");
		when(jwtService.extractRole("good-token")).thenReturn("PASSENGER");

		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("Authorization", "Bearer good-token");
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = mock(FilterChain.class);

		filter.doFilter(request, response, chain);

		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		assertThat(auth).isNotNull();
		assertThat(auth.getName()).isEqualTo("bob@example.com");
		assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_PASSENGER");
		verify(chain).doFilter(request, response);
	}

	@Test
	@DisplayName("Should not authenticate when token is invalid or missing")
	void ignoresInvalidBearerToken() throws Exception {
		when(jwtService.isTokenValid("bad-token")).thenReturn(false);

		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("Authorization", "Bearer bad-token");
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = mock(FilterChain.class);

		filter.doFilter(request, response, chain);

		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
		verify(chain).doFilter(request, response);
	}
}
