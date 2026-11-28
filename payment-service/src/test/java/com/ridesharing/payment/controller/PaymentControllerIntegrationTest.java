package com.ridesharing.payment.controller;

import com.ridesharing.payment.repository.PaymentTransactionRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentControllerIntegrationTest {

	private static final SecretKey KEY = Keys.hmacShaKeyFor(
			"rideSharingSecretKeyForJwtAuthentication2026Secure".getBytes(StandardCharsets.UTF_8));

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private PaymentTransactionRepository repository;

	@BeforeEach
	void clean() {
		repository.deleteAll();
	}

	private String jwt(String email, String role) {
		return Jwts.builder()
				.subject(email)
				.claim("role", role)
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(KEY)
				.compact();
	}

	@Test
	@DisplayName("Full payment order creation, validation, signature failure, sandbox checkout, and refund")
	void fullPaymentLifecycle() throws Exception {
		mockMvc.perform(get("/api/payments/test"))
				.andExpect(status().isOk())
				.andExpect(content().string("Payment Service Working!"));

		mockMvc.perform(post("/api/payments/orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnauthorized());

		String passengerJwt = jwt("sneha@urbanglide.test", "PASSENGER");

		mockMvc.perform(post("/api/payments/orders")
				.header("Authorization", "Bearer " + passengerJwt)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Validation failed"));

		String orderJson = """
				{
				  "referenceType": "BOOKING",
				  "referenceId": 51,
				  "passengerId": 9,
				  "passengerName": "Sneha Nair",
				  "driverId": 3,
				  "amount": 550.0,
				  "paymentMethod": "UPI",
				  "routeSummary": "Madhapur -> Airport"
				}
				""";

		MvcResult created = mockMvc.perform(post("/api/payments/orders")
				.header("Authorization", "Bearer " + passengerJwt)
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.transaction.status").value("CREATED"))
				.andExpect(jsonPath("$.amountInPaise").value(55000))
				.andReturn();

		JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
		long txId = node.get("transaction").get("id").asLong();
		String orderId = node.get("transaction").get("razorpayOrderId").asText();

		String badVerify = """
				{
				  "razorpayOrderId": "%s",
				  "razorpayPaymentId": "pay_bad",
				  "razorpaySignature": "invalid"
				}
				""".formatted(orderId);

		mockMvc.perform(post("/api/payments/verify")
				.header("Authorization", "Bearer " + passengerJwt)
				.contentType(MediaType.APPLICATION_JSON)
				.content(badVerify))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/payments/sandbox/complete/" + txId)
				.header("Authorization", "Bearer " + passengerJwt)
				.param("paymentMethod", "UPI"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PAID"));

		mockMvc.perform(get("/api/payments/my")
				.header("Authorization", "Bearer " + passengerJwt))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(txId))
				.andExpect(jsonPath("$[0].status").value("PAID"));

		mockMvc.perform(post("/api/payments/reference/BOOKING/51/refund")
				.header("Authorization", "Bearer " + passengerJwt)
				.param("reason", "Ride cancelled"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REFUNDED"));
	}
}
