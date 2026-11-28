package com.ridesharing.ride.controller;

import com.ridesharing.ride.client.UserClient;
import com.ridesharing.ride.dto.UserProfileResponse;
import com.ridesharing.ride.repository.BookingRepository;
import com.ridesharing.ride.repository.DriverLocationRepository;
import com.ridesharing.ride.repository.RideRepository;
import com.ridesharing.ride.repository.RideRequestRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RideAndBookingIntegrationTest {

	private static final SecretKey KEY = Keys.hmacShaKeyFor(
			"rideSharingSecretKeyForJwtAuthentication2026Secure".getBytes(StandardCharsets.UTF_8));

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private RideRepository rideRepository;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private DriverLocationRepository driverLocationRepository;

	@Autowired
	private RideRequestRepository rideRequestRepository;

	@MockitoBean
	private UserClient userClient;

	@BeforeEach
	void cleanDb() {
		bookingRepository.deleteAll();
		rideRepository.deleteAll();
		driverLocationRepository.deleteAll();
		rideRequestRepository.deleteAll();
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

	private UserProfileResponse profile(Long id, Long authUserId, String name, String role) {
		UserProfileResponse res = new UserProfileResponse();
		res.setId(id);
		res.setAuthUserId(authUserId);
		res.setName(name);
		res.setRole(role);
		return res;
	}

	@Test
	@DisplayName("Full ride creation, search, booking accept, seat exhaustion to FULL, and cancel seat restoration")
	void fullScheduledRideAndBookingLifecycle() throws Exception {
		String driverToken = createJwt("driver@example.com", "DRIVER");
		String passengerToken = createJwt("passenger@example.com", "PASSENGER");

		UserProfileResponse driverProfile = profile(10L, 101L, "Alice Driver", "DRIVER");
		UserProfileResponse passengerProfile = profile(20L, 202L, "Bob Passenger", "PASSENGER");

		when(userClient.getMyProfile()).thenReturn(driverProfile);
		when(userClient.getUserProfileById(20L)).thenReturn(passengerProfile);

		// 1. Unauthenticated POST /api/rides returns 401
		mockMvc.perform(post("/api/rides")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
				.andExpect(status().isUnauthorized());

		// 2. Driver creates ride with 2 seats
		String createRideJson = """
				{
				  "driverId": 101,
				  "pickupLocation": "Hyderabad",
				  "dropLocation": "Bangalore",
				  "rideDate": "2026-12-01",
				  "rideTime": "08:00",
				  "availableSeats": 2,
				  "price": 1200.0
				}
				""";

		MvcResult rideResult = mockMvc.perform(post("/api/rides")
				.header("Authorization", "Bearer " + driverToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(createRideJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("AVAILABLE"))
				.andExpect(jsonPath("$.availableSeats").value(2))
				.andReturn();

		long rideId = objectMapper.readTree(rideResult.getResponse().getContentAsString()).get("id").asLong();

		// 3. Public search finds the ride
		mockMvc.perform(get("/api/rides/search")
				.param("pickupLocation", "Hyderabad")
				.param("dropLocation", "Bangalore"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(rideId));

		// 4. Passenger books 2 seats
		String bookingJson = """
				{
				  "rideId": %d,
				  "passengerId": 20,
				  "seatsBooked": 2
				}
				""".formatted(rideId);

		MvcResult bookingResult = mockMvc.perform(post("/api/bookings")
				.header("Authorization", "Bearer " + passengerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(bookingJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.totalPrice").value(2400.0))
				.andReturn();

		long bookingId = objectMapper.readTree(bookingResult.getResponse().getContentAsString()).get("id").asLong();
		String bookingOtp = objectMapper.readTree(bookingResult.getResponse().getContentAsString()).get("otp").asText();

		// 5. Driver fetches bookings and sees passenger name resolved via UserClient (without OTP leak)
		mockMvc.perform(get("/api/bookings/driver")
				.header("Authorization", "Bearer " + driverToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(bookingId))
				.andExpect(jsonPath("$[0].passengerName").value("Bob Passenger"));

		// 6. Wrong OTP is rejected with 400; exact OTP confirms booking and transitions ride to FULL
		mockMvc.perform(put("/api/bookings/" + bookingId + "/accept")
				.header("Authorization", "Bearer " + driverToken)
				.param("otp", "0000"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(put("/api/bookings/" + bookingId + "/accept")
				.header("Authorization", "Bearer " + driverToken)
				.param("otp", bookingOtp))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CONFIRMED"));

		mockMvc.perform(get("/api/rides/" + rideId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.availableSeats").value(0))
				.andExpect(jsonPath("$.status").value("FULL"));

		// 7. Cancelling confirmed booking restores 2 seats and sets ride AVAILABLE again
		mockMvc.perform(put("/api/bookings/" + bookingId + "/cancel")
				.header("Authorization", "Bearer " + passengerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"));

		mockMvc.perform(get("/api/rides/" + rideId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.availableSeats").value(2))
				.andExpect(jsonPath("$.status").value("AVAILABLE"));

		// 8. Re-cancelling returns 409 Conflict
		mockMvc.perform(put("/api/bookings/" + bookingId + "/cancel")
				.header("Authorization", "Bearer " + passengerToken))
				.andExpect(status().isConflict());
	}

	@Test
	@DisplayName("Instant ride request flow: driver location, nearby Haversine search, create & accept request")
	void instantRideRequestLifecycleAndValidation() throws Exception {
		String token = createJwt("user@example.com", "PASSENGER");

		// Invalid latitude fails validation with 400
		mockMvc.perform(put("/api/ride-requests/driver-location")
				.header("Authorization", "Bearer " + token)
				.param("driverId", "101")
				.param("latitude", "120.0")
				.param("longitude", "78.48"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Validation failed"));

		// Update nearby and far drivers
		mockMvc.perform(put("/api/ride-requests/driver-location")
				.header("Authorization", "Bearer " + token)
				.param("driverId", "101")
				.param("latitude", "17.388")
				.param("longitude", "78.487")
				.param("online", "true")
				.param("available", "true"))
				.andExpect(status().isOk());

		mockMvc.perform(put("/api/ride-requests/driver-location")
				.header("Authorization", "Bearer " + token)
				.param("driverId", "102")
				.param("latitude", "18.500")
				.param("longitude", "78.487")
				.param("online", "true")
				.param("available", "true"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/ride-requests/nearby")
				.header("Authorization", "Bearer " + token)
				.param("latitude", "17.385")
				.param("longitude", "78.486"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].driverId").value(101));

		String reqJson = """
				{
				  "pickupLatitude": 17.385,
				  "pickupLongitude": 78.486,
				  "destinationLatitude": 17.440,
				  "destinationLongitude": 78.348,
				  "distanceKm": 16.5,
				  "estimatedFare": 320.0
				}
				""";

		MvcResult created = mockMvc.perform(post("/api/ride-requests")
				.header("Authorization", "Bearer " + token)
				.param("passengerId", "20")
				.contentType(MediaType.APPLICATION_JSON)
				.content(reqJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SEARCHING"))
				.andReturn();

		long reqId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
		String instantOtp = objectMapper.readTree(created.getResponse().getContentAsString()).get("otp").asText();

		mockMvc.perform(post("/api/ride-requests/" + reqId + "/accept")
				.header("Authorization", "Bearer " + token)
				.param("driverId", "101")
				.param("otp", "0000"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/ride-requests/" + reqId + "/accept")
				.header("Authorization", "Bearer " + token)
				.param("driverId", "101")
				.param("otp", instantOtp))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DRIVER_ACCEPTED"))
				.andExpect(jsonPath("$.acceptedDriverId").value(101));

		mockMvc.perform(get("/api/ride-requests/passenger/20")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].status").value("DRIVER_ACCEPTED"));

		mockMvc.perform(get("/api/ride-requests/driver/101")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(reqId));

		mockMvc.perform(post("/api/ride-requests/" + reqId + "/status")
				.header("Authorization", "Bearer " + token)
				.param("status", "ONGOING"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ONGOING"));

		mockMvc.perform(post("/api/ride-requests/" + reqId + "/status")
				.header("Authorization", "Bearer " + token)
				.param("status", "COMPLETED"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("COMPLETED"));

		// Second accept returns 409 Conflict
		mockMvc.perform(post("/api/ride-requests/" + reqId + "/accept")
				.header("Authorization", "Bearer " + token)
				.param("driverId", "102"))
				.andExpect(status().isConflict());
	}
}
