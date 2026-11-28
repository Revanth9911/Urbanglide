package com.ridesharing.auth.contract;

import com.ridesharing.auth.client.UserClient;
import com.ridesharing.auth.dto.UserProfileRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * Consumer contract test verifying auth-service's UserClient against user-service producer stubs.
 */
@SpringBootTest
@AutoConfigureStubRunner(
		ids = "com.ridesharing:user-service:+:stubs:18082",
		stubsMode = StubRunnerProperties.StubsMode.LOCAL)
@TestPropertySource(properties = {
		"spring.cloud.discovery.client.simple.instances.user-service[0].uri=http://localhost:18082"
})
class UserClientContractTest {

	@Autowired
	private UserClient userClient;

	@Test
	@DisplayName("UserClient.createProfile should satisfy user-service POST /api/users/profile contract")
	void createProfileMatchesProducerContract() {
		UserProfileRequest request = new UserProfileRequest(
				101L,
				"Alice Driver",
				"alice@example.com",
				"+919876543210",
				null,
				"DRIVER");

		assertThatNoException().isThrownBy(() -> userClient.createProfile(request));
	}
}
