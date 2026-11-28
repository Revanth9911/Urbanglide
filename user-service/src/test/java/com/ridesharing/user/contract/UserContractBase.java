package com.ridesharing.user.contract;

import com.ridesharing.user.entity.UserProfile;
import com.ridesharing.user.security.JwtService;
import com.ridesharing.user.service.UserProfileService;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Base class for Spring Cloud Contract Verifier tests generated for user-service.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
public abstract class UserContractBase {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UserProfileService userProfileService;

	@MockitoBean
	private JwtService jwtService;

	@BeforeEach
	void setupContractStubs() {
		RestAssuredMockMvc.mockMvc(mockMvc);

		UserProfile alice = new UserProfile(101L, "Alice Driver", "alice@example.com", "+919876543210", null,
				"DRIVER", 5.0);
		ReflectionTestUtils.setField(alice, "id", 10L);

		UserProfile bob = new UserProfile(202L, "Bob Passenger", "bob@example.com", "+919111222333", null,
				"PASSENGER", 5.0);
		ReflectionTestUtils.setField(bob, "id", 20L);

		when(jwtService.isTokenValid("valid-driver-token")).thenReturn(true);
		when(jwtService.extractEmail("valid-driver-token")).thenReturn("alice@example.com");
		when(jwtService.extractRole("valid-driver-token")).thenReturn("DRIVER");

		when(userProfileService.createProfile(eq(101L), eq("Alice Driver"), eq("alice@example.com"),
				eq("+919876543210"), eq("DRIVER"), any())).thenReturn(alice);
		when(userProfileService.getProfileByEmail("alice@example.com")).thenReturn(alice);
		when(userProfileService.getProfile(101L)).thenReturn(alice);
		when(userProfileService.getProfileById(20L)).thenReturn(bob);
	}
}
