package com.ridesharing.user.contract;

import com.ridesharing.user.client.AuthClient;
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
 * Consumer contract test verifying user-service's AuthClient and FeignConfig Bearer propagation
 * against auth-service Spring Cloud Contract stubs.
 */
@SpringBootTest
@AutoConfigureStubRunner(
		ids = "com.ridesharing:auth-service:+:stubs:18081",
		stubsMode = StubRunnerProperties.StubsMode.LOCAL)
@TestPropertySource(properties = {
		"spring.cloud.discovery.client.simple.instances.auth-service[0].uri=http://localhost:18081"
})
class AuthClientContractTest {

	@Autowired
	private AuthClient authClient;

	@AfterEach
	void cleanupRequestContext() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	@DisplayName("AuthClient.getUserByEmail should propagate Bearer token and satisfy auth-service contract")
	void getUserByEmailMatchesProducerContract() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("Authorization", "Bearer valid-user-token");
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

		String result = authClient.getUserByEmail("alice@example.com");
		assertThat(result).isEqualTo("User found: alice@example.com");
	}
}
