package com.ridesharing.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiGatewayRouteIntegrationTest {

	private static WireMockServer downstreamServer;

	@BeforeAll
	static void startWireMock() {
		downstreamServer = new WireMockServer(WireMockConfiguration.options().dynamicPort());
		downstreamServer.start();
	}

	@AfterAll
	static void stopWireMock() {
		if (downstreamServer != null) {
			downstreamServer.stop();
		}
	}

	@DynamicPropertySource
	static void overrideGatewayRoutes(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.AUTH-SERVICE[0].uri",
				() -> "http://localhost:" + downstreamServer.port());
		registry.add("spring.cloud.discovery.client.simple.instances.USER-SERVICE[0].uri",
				() -> "http://localhost:" + downstreamServer.port());
		registry.add("spring.cloud.discovery.client.simple.instances.RIDE-SERVICE[0].uri",
				() -> "http://localhost:" + downstreamServer.port());
	}

	@LocalServerPort
	private int gatewayPort;

	@Autowired
	private RouteDefinitionLocator routeDefinitionLocator;

	@Test
	@DisplayName("Should configure all 5 service routes and proxy requests with CORS headers")
	void routesConfiguredAndProxiesDownstreamRequests() throws Exception {
		List<RouteDefinition> routes = routeDefinitionLocator.getRouteDefinitions().collectList().block();
		assertThat(routes)
				.extracting(RouteDefinition::getId)
				.containsExactlyInAnyOrder(
						"auth-service",
						"user-service",
						"ride-service",
						"booking-service",
						"ride-request-service");

		downstreamServer.stubFor(WireMock.get(urlEqualTo("/api/auth/test"))
				.willReturn(aResponse().withStatus(200).withBody("Auth Service is Running!")));
		downstreamServer.stubFor(WireMock.get(urlEqualTo("/api/rides/test"))
				.willReturn(aResponse().withStatus(200).withBody("Ride Service is Running!")));

		HttpClient client = HttpClient.newHttpClient();

		HttpResponse<String> authRes = client.send(
				HttpRequest.newBuilder()
						.uri(URI.create("http://localhost:" + gatewayPort + "/api/auth/test"))
						.header("Origin", "http://localhost:5173")
						.GET()
						.build(),
				HttpResponse.BodyHandlers.ofString());

		assertThat(authRes.statusCode()).isEqualTo(200);
		assertThat(authRes.body()).isEqualTo("Auth Service is Running!");
		assertThat(authRes.headers().firstValue("Access-Control-Allow-Origin"))
				.contains("http://localhost:5173");

		HttpResponse<String> rideRes = client.send(
				HttpRequest.newBuilder()
						.uri(URI.create("http://localhost:" + gatewayPort + "/api/rides/test"))
						.GET()
						.build(),
				HttpResponse.BodyHandlers.ofString());

		assertThat(rideRes.statusCode()).isEqualTo(200);
		assertThat(rideRes.body()).isEqualTo("Ride Service is Running!");
	}
}
