package com.ridesharing.ride.service;

import com.ridesharing.ride.client.UserClient;
import com.ridesharing.ride.dto.UserProfileResponse;
import com.ridesharing.ride.entity.Ride;
import com.ridesharing.ride.repository.RideRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RideServiceTest {

	@Mock
	private RideRepository rideRepository;

	@Mock
	private UserClient userClient;

	@InjectMocks
	private RideService rideService;

	private UserProfileResponse profile(Long authUserId, String role) {
		UserProfileResponse user = new UserProfileResponse();
		user.setId(authUserId * 10);
		user.setAuthUserId(authUserId);
		user.setName("Test User");
		user.setRole(role);
		return user;
	}

	private Ride validRide(Long driverId) {
		return new Ride(driverId, "Hyderabad", "Bangalore", "2026-12-01", "08:30", 3, 1200.0, null);
	}

	@Test
	@DisplayName("Should create ride for authenticated driver and default blank status to AVAILABLE")
	void createRideSuccess() {
		when(userClient.getMyProfile()).thenReturn(profile(101L, "DRIVER"));
		when(rideRepository.save(any(Ride.class))).thenAnswer(inv -> {
			Ride r = inv.getArgument(0);
			ReflectionTestUtils.setField(r, "id", 1L);
			return r;
		});

		Ride created = rideService.createRide(validRide(101L));

		assertThat(created.getId()).isEqualTo(1L);
		assertThat(created.getStatus()).isEqualTo("AVAILABLE");
		assertThat(created.getAvailableSeats()).isEqualTo(3);
	}

	@Test
	@DisplayName("Should enforce driver role, ownership, seats, and price on createRide")
	void createRideValidationAndAuthorization() {
		when(userClient.getMyProfile()).thenReturn(null);
		assertThatThrownBy(() -> rideService.createRide(validRide(101L)))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.UNAUTHORIZED);

		when(userClient.getMyProfile()).thenReturn(profile(101L, "PASSENGER"));
		assertThatThrownBy(() -> rideService.createRide(validRide(101L)))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.FORBIDDEN);

		when(userClient.getMyProfile()).thenReturn(profile(101L, "DRIVER"));
		assertThatThrownBy(() -> rideService.createRide(validRide(999L)))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.FORBIDDEN);

		Ride zeroSeats = validRide(101L);
		zeroSeats.setAvailableSeats(0);
		assertThatThrownBy(() -> rideService.createRide(zeroSeats))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.BAD_REQUEST);

		Ride badPrice = validRide(101L);
		badPrice.setPrice(0.0);
		assertThatThrownBy(() -> rideService.createRide(badPrice))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	@DisplayName("Should update ride details without overwriting availableSeats and keep FULL when zero seats")
	void updateRidePreservesAvailableSeatsAndEnforcesFullStatus() {
		Ride existing = new Ride(101L, "A", "B", "2026-12-01", "09:00", 0, 500.0, "FULL");
		ReflectionTestUtils.setField(existing, "id", 5L);

		Ride update = new Ride(101L, "A1", "B1", "2026-12-02", "10:00", 4, 650.0, "AVAILABLE");

		when(rideRepository.findById(5L)).thenReturn(Optional.of(existing));
		when(userClient.getMyProfile()).thenReturn(profile(101L, "DRIVER"));
		when(rideRepository.save(any(Ride.class))).thenAnswer(inv -> inv.getArgument(0));

		Ride saved = rideService.updateRide(5L, update);

		assertThat(saved.getPickupLocation()).isEqualTo("A1");
		assertThat(saved.getDropLocation()).isEqualTo("B1");
		assertThat(saved.getPrice()).isEqualTo(650.0);
		assertThat(saved.getAvailableSeats()).isEqualTo(0);
		assertThat(saved.getStatus()).isEqualTo("FULL");
	}

	@Test
	@DisplayName("Should forbid deleting another driver's ride and allow owner driver deletion")
	void deleteRideOwnershipAndSuccess() {
		Ride ride = validRide(101L);
		ReflectionTestUtils.setField(ride, "id", 9L);
		when(rideRepository.findById(9L)).thenReturn(Optional.of(ride));

		when(userClient.getMyProfile()).thenReturn(profile(202L, "DRIVER"));
		assertThatThrownBy(() -> rideService.deleteRide(9L))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.FORBIDDEN);

		when(userClient.getMyProfile()).thenReturn(profile(101L, "DRIVER"));
		rideService.deleteRide(9L);
		verify(rideRepository).delete(ride);
	}

	@Test
	@DisplayName("Should query rides by ID, driver, status, and route")
	void queryRides() {
		Ride r = validRide(101L);
		r.setStatus("AVAILABLE");
		when(rideRepository.findAll()).thenReturn(List.of(r));
		when(rideRepository.findByDriverId(101L)).thenReturn(List.of(r));
		when(rideRepository.findByStatus("AVAILABLE")).thenReturn(List.of(r));
		when(rideRepository.findByPickupLocationAndDropLocation("Hyderabad", "Bangalore")).thenReturn(List.of(r));
		when(rideRepository.findById(77L)).thenReturn(Optional.empty());

		assertThat(rideService.getAllRides()).hasSize(1);
		assertThat(rideService.getRidesByDriver(101L)).hasSize(1);
		assertThat(rideService.getRidesByStatus("AVAILABLE")).hasSize(1);
		assertThat(rideService.searchRides("Hyderabad", "Bangalore")).hasSize(1);
		assertThatThrownBy(() -> rideService.getRideById(77L))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.NOT_FOUND);
	}
}
