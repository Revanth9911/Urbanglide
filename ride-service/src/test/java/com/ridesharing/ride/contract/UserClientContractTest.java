package com.ridesharing.ride.contract;

import com.ridesharing.ride.client.UserClient;
import com.ridesharing.ride.dto.UserProfileResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consumer contract test verifying ride-service's UserClient and FeignClientConfig Bearer propagation
 * against user-service Spring Cloud Contract stubs.
 */
@SpringBootTest
@AutoConfigureStubRunner(
		ids = "com.ridesharing:user-service:+:stubs:18083",
		stubsMode = StubRunnerProperties.StubsMode.LOCAL)
@TestPropertySource(properties = {
		"spring.cloud.contract.stubrunner.idsToServiceIds.user-service=USER-SERVICE"
})
class UserClientContractTest {

	@Autowired
	private UserClient userClient;

	@AfterEach
	void cleanupRequestContext() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	@DisplayName("UserClient should propagate Bearer token and deserialize profile contracts")
	void userClientSatisfiesAllUserProfileContracts() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("Authorization", "Bearer valid-driver-token");
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

		UserProfileResponse myProfile = userClient.getMyProfile();
		assertThat(myProfile).isNotNull();
		assertThat(myProfile.getId()).isEqualTo(10L);
		assertThat(myProfile.getAuthUserId()).isEqualTo(101L);
		assertThat(myProfile.getName()).isEqualTo("Alice Driver");
		assertThat(myProfile.getRole()).isEqualTo("DRIVER");

		UserProfileResponse byAuthId = userClient.getUserProfile(101L);
		assertThat(byAuthId).isNotNull();
		assertThat(byAuthId.getEmail()).isEqualTo("alice@example.com");

		UserProfileResponse byProfileId = userClient.getUserProfileById(20L);
		assertThat(byProfileId).isNotNull();
		assertThat(byProfileId.getId()).isEqualTo(20L);
		assertThat(byProfileId.getName()).isEqualTo("Bob Passenger");
		assertThat(byProfileId.getRole()).isEqualTo("PASSENGER");
	}
}
