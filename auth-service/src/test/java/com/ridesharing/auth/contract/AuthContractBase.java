package com.ridesharing.auth.contract;

import com.ridesharing.auth.service.AuthService;
import com.ridesharing.auth.service.JWTService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.impl.DefaultClaims;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;

/**
 * Base class for Spring Cloud Contract Verifier tests generated for auth-service.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
public abstract class AuthContractBase {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private JWTService jwtService;

	@BeforeEach
	void setupContractStubs() {
		RestAssuredMockMvc.mockMvc(mockMvc);

		Claims claims = new DefaultClaims(Map.of("sub", "alice@example.com", "role", "DRIVER"));
		when(jwtService.isTokenValid("valid-user-token")).thenReturn(true);
		when(jwtService.extractEmail("valid-user-token")).thenReturn("alice@example.com");
		when(jwtService.extractClaims("valid-user-token")).thenReturn(claims);
	}
}
