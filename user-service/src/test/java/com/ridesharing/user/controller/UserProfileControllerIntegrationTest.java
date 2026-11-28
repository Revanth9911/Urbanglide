package com.ridesharing.user.controller;

import com.ridesharing.user.repository.UserProfileRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class UserProfileControllerIntegrationTest {

	private static final SecretKey KEY = Keys.hmacShaKeyFor(
			"rideSharingSecretKeyForJwtAuthentication2026Secure".getBytes(StandardCharsets.UTF_8));

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserProfileRepository repository;

	@Autowired
	private ObjectMapper objectMapper;

	@BeforeEach
	void cleanDb() {
		repository.deleteAll();
	}

	private String createJwt(String email, String role) {
		return Jwts.builder()
				.subject(email)
				.claim("role", role)
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(KEY)
				.compact();
	}

	@Test
	@DisplayName("Should create JSON profile, enforce auth on GET /profile, and serve profile by authUserId and id")
	void createAndFetchUserProfileFlow() throws Exception {
		String body = """
				{
				  "authUserId": 101,
				  "name": "Alice Driver",
				  "email": "alice@example.com",
				  "phone": "+919876543210",
				  "role": "DRIVER"
				}
				""";

		MvcResult created = mockMvc.perform(post("/api/users/profile")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authUserId").value(101))
				.andExpect(jsonPath("$.rating").value(5.0))
				.andReturn();

		JsonNode json = objectMapper.readTree(created.getResponse().getContentAsString());
		long profileId = json.get("id").asLong();

		// Duplicate authUserId returns 409 Conflict
		mockMvc.perform(post("/api/users/profile")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
				.andExpect(status().isConflict());

		// Protected endpoint without token returns 401 JSON
		mockMvc.perform(get("/api/users/profile"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("Unauthorized"));

		String token = createJwt("alice@example.com", "DRIVER");

		mockMvc.perform(get("/api/users/profile")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("alice@example.com"));

		mockMvc.perform(get("/api/users/profile/101")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Alice Driver"));

		mockMvc.perform(get("/api/users/profile/id/" + profileId)
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(profileId));

		mockMvc.perform(get("/api/users/profile/99999")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());

		// Update profile via PUT /api/users/profile (JSON)
		String updateBody = """
				{
				  "name": "Alice Updated",
				  "phone": "+919999888877",
				  "gender": "Female",
				  "city": "Hyderabad",
				  "vehicleModel": "Hyundai Creta",
				  "vehicleNumber": "TS09AB1234",
				  "bio": "Daily IT corridor commuter"
				}
				""";

		mockMvc.perform(put("/api/users/profile")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(updateBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Alice Updated"))
				.andExpect(jsonPath("$.gender").value("Female"))
				.andExpect(jsonPath("$.city").value("Hyderabad"))
				.andExpect(jsonPath("$.vehicleModel").value("Hyundai Creta"))
				.andExpect(jsonPath("$.vehicleNumber").value("TS09AB1234"));
	}

	@Test
	@DisplayName("Should support multipart image upload, serve image, and block path traversal")
	void multipartUploadAndImageRetrievalSecurity() throws Exception {
		MockMultipartFile image = new MockMultipartFile("profileImage", "avatar.png", "image/png",
				new byte[] { (byte) 137, 80, 78, 71 });

		MvcResult res = mockMvc.perform(multipart("/api/users/profile")
				.file(image)
				.param("authUserId", "202")
				.param("name", "Bob Passenger")
				.param("email", "bob@example.com")
				.param("phone", "9876543210")
				.param("role", "PASSENGER"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profileImage").isNotEmpty())
				.andReturn();

		String imageName = objectMapper.readTree(res.getResponse().getContentAsString()).get("profileImage").asString();
		assertThat(imageName).endsWith(".png");

		mockMvc.perform(get("/api/users/profile-images/" + imageName))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG));

		mockMvc.perform(get("/api/users/profile-images/does-not-exist.png"))
				.andExpect(status().isNotFound());

		mockMvc.perform(get("/api/users/profile-images/..secret.png"))
				.andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("Should return 400 validation errors on invalid profile payload")
	void validationRejectsInvalidProfile() throws Exception {
		String invalid = """
				{
				  "authUserId": -5,
				  "name": "",
				  "email": "invalid",
				  "role": "BOSS"
				}
				""";

		mockMvc.perform(post("/api/users/profile")
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalid))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Validation failed"))
				.andExpect(jsonPath("$.fieldErrors.authUserId").exists())
				.andExpect(jsonPath("$.fieldErrors.name").exists())
				.andExpect(jsonPath("$.fieldErrors.email").exists())
				.andExpect(jsonPath("$.fieldErrors.role").exists());
	}
}
