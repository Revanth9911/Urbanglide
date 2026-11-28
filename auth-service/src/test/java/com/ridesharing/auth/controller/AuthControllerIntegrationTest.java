package com.ridesharing.auth.controller;

import com.ridesharing.auth.client.UserClient;
import com.ridesharing.auth.dto.UserProfileRequest;
import com.ridesharing.auth.repository.AuthUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AuthUserRepository authUserRepository;

	@Autowired
	private ObjectMapper objectMapper;

	@MockitoBean
	private UserClient userClient;

	@BeforeEach
	void cleanDb() {
		authUserRepository.deleteAll();
	}

	@Test
	@DisplayName("GET /api/auth/test should return health banner without authentication")
	void healthEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/api/auth/test"))
				.andExpect(status().isOk())
				.andExpect(content().string("Auth Service is Running!"));
	}

	@Test
	@DisplayName("Should register, login, and access protected /me and /user endpoints with real JWT")
	void fullRegisterLoginAndAuthenticatedAccessFlow() throws Exception {
		String registerBody = """
				{
				  "name": "Alice Driver",
				  "email": "alice@example.com",
				  "phone": "+919876543210",
				  "password": "password123",
				  "role": "DRIVER"
				}
				""";

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registerBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("alice@example.com"))
				.andExpect(jsonPath("$.role").value("DRIVER"));

		verify(userClient).createProfile(any(UserProfileRequest.class));

		// Duplicate registration should fail cleanly with 400
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registerBody))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Email already registered"));

		String loginBody = """
				{
				  "email": "alice@example.com",
				  "password": "password123"
				}
				""";

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(loginBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").isNotEmpty())
				.andExpect(jsonPath("$.role").value("DRIVER"))
				.andReturn();

		JsonNode json = objectMapper.readTree(loginResult.getResponse().getContentAsString());
		String token = json.get("token").asString();
		assertThat(token).isNotBlank();

		// Unauthenticated /me is rejected
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isForbidden());

		// Authenticated /me and /user succeed
		mockMvc.perform(get("/api/auth/me")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(content().string("Authenticated user: alice@example.com"));

		mockMvc.perform(get("/api/auth/user")
				.param("email", "alice@example.com")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(content().string("User found: alice@example.com"));
	}

	@Test
	@DisplayName("Should return 400 with fieldErrors on invalid registration or login payloads and 401 on bad credentials")
	void validationAndUnauthorizedResponses() throws Exception {
		String invalidRegister = """
				{
				  "name": "",
				  "email": "bad-email",
				  "password": "12",
				  "role": "SUPERADMIN"
				}
				""";

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalidRegister))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Validation failed"))
				.andExpect(jsonPath("$.fieldErrors.name").exists())
				.andExpect(jsonPath("$.fieldErrors.email").exists())
				.andExpect(jsonPath("$.fieldErrors.password").exists())
				.andExpect(jsonPath("$.fieldErrors.role").exists());

		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"nobody@example.com\",\"password\":\"wrongpass\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("Invalid email or password"));
	}
}
