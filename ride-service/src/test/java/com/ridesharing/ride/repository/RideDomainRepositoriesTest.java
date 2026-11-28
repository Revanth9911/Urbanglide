package com.ridesharing.ride.repository;

import com.ridesharing.ride.entity.Booking;
import com.ridesharing.ride.entity.DriverLocation;
import com.ridesharing.ride.entity.Ride;
import com.ridesharing.ride.entity.RideRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RideDomainRepositoriesTest {

	@Autowired
	private RideRepository rideRepository;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private DriverLocationRepository driverLocationRepository;

	@Autowired
	private RideRequestRepository rideRequestRepository;

	@Test
	@DisplayName("Should execute custom queries across Ride, Booking, DriverLocation, and RideRequest repositories")
	void queryMethodsAndPrePersistDefaults() {
		Ride ride1 = rideRepository.saveAndFlush(
				new Ride(101L, "Hyderabad", "Bangalore", "2026-12-01", "08:00", 3, 950.0, "AVAILABLE"));
		Ride ride2 = rideRepository.saveAndFlush(
				new Ride(102L, "Pune", "Mumbai", "2026-12-01", "09:00", 0, 500.0, "FULL"));

		assertThat(rideRepository.findByDriverId(101L)).containsExactly(ride1);
		assertThat(rideRepository.findByStatus("FULL")).containsExactly(ride2);
		assertThat(rideRepository.findByPickupLocationAndDropLocation("Hyderabad", "Bangalore")).containsExactly(ride1);
		assertThat(rideRepository.findByIdForUpdate(ride1.getId())).isPresent();

		Booking b1 = bookingRepository.saveAndFlush(new Booking(ride1.getId(), 20L, 1, 950.0, "PENDING"));
		bookingRepository.saveAndFlush(new Booking(ride2.getId(), 21L, 2, 1000.0, "CONFIRMED"));

		assertThat(bookingRepository.findByPassengerId(20L)).containsExactly(b1);
		assertThat(bookingRepository.findByRideId(ride1.getId())).containsExactly(b1);
		assertThat(bookingRepository.findByRideIdIn(List.of(ride1.getId(), ride2.getId()))).hasSize(2);
		assertThat(bookingRepository.existsByRideIdAndPassengerIdAndStatus(ride1.getId(), 20L, "PENDING")).isTrue();
		assertThat(bookingRepository.existsByRideIdAndPassengerIdAndStatus(ride1.getId(), 20L, "CONFIRMED")).isFalse();

		DriverLocation onlineAvailable = new DriverLocation();
		onlineAvailable.setDriverId(101L);
		onlineAvailable.setLatitude(17.385);
		onlineAvailable.setLongitude(78.486);
		onlineAvailable.setOnline(true);
		onlineAvailable.setAvailable(true);
		onlineAvailable.setUpdatedAt(LocalDateTime.now());
		driverLocationRepository.saveAndFlush(onlineAvailable);

		DriverLocation offline = new DriverLocation();
		offline.setDriverId(102L);
		offline.setLatitude(17.39);
		offline.setLongitude(78.49);
		offline.setOnline(false);
		offline.setAvailable(true);
		driverLocationRepository.saveAndFlush(offline);

		assertThat(driverLocationRepository.findByOnlineTrueAndAvailableTrue())
				.extracting(DriverLocation::getDriverId)
				.containsExactly(101L);

		RideRequest req = new RideRequest();
		req.setPassengerId(20L);
		req.setPickupLatitude(17.385);
		req.setPickupLongitude(78.486);
		req.setDestinationLatitude(17.440);
		req.setDestinationLongitude(78.348);
		RideRequest savedReq = rideRequestRepository.saveAndFlush(req);

		assertThat(savedReq.getStatus()).isEqualTo("SEARCHING");
		assertThat(savedReq.getCreatedAt()).isNotNull();
		assertThat(rideRequestRepository.findByStatus("SEARCHING")).containsExactly(savedReq);
	}
}
