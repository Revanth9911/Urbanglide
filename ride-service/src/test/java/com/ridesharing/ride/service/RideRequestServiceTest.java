package com.ridesharing.ride.service;

import com.ridesharing.ride.entity.DriverLocation;
import com.ridesharing.ride.entity.RideRequest;
import com.ridesharing.ride.exception.BusinessConflictException;
import com.ridesharing.ride.exception.BusinessValidationException;
import com.ridesharing.ride.exception.ResourceNotFoundException;
import com.ridesharing.ride.repository.DriverLocationRepository;
import com.ridesharing.ride.repository.RideRequestRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RideRequestServiceTest {

	@Mock
	private RideRequestRepository requestRepository;

	@Mock
	private DriverLocationRepository locationRepository;

	@InjectMocks
	private RideRequestService rideRequestService;

	private DriverLocation driverAt(Long id, Double lat, Double lon) {
		DriverLocation loc = new DriverLocation();
		loc.setDriverId(id);
		loc.setLatitude(lat);
		loc.setLongitude(lon);
		loc.setOnline(true);
		loc.setAvailable(true);
		return loc;
	}

	@Test
	@DisplayName("Should create SEARCHING ride request with cleared driver and timestamp")
	void createRequestSetsDefaults() {
		RideRequest req = new RideRequest();
		req.setPickupLatitude(17.3850);
		req.setPickupLongitude(78.4867);
		req.setDestinationLatitude(17.4400);
		req.setDestinationLongitude(78.3489);
		req.setAcceptedDriverId(999L);
		req.setStatus("ACCEPTED");

		when(requestRepository.save(any(RideRequest.class))).thenAnswer(inv -> inv.getArgument(0));

		RideRequest saved = rideRequestService.createRequest(25L, req);

		assertThat(saved.getPassengerId()).isEqualTo(25L);
		assertThat(saved.getStatus()).isEqualTo("SEARCHING");
		assertThat(saved.getAcceptedDriverId()).isNull();
		assertThat(saved.getCreatedAt()).isNotNull();
	}

	@Test
	@DisplayName("Should find drivers within 5km sorted nearest-first and exclude out-of-range or null coords")
	void findNearbyDriversFiltersAndSortsByHaversineDistance() {
		// Center: (17.3850, 78.4867)
		DriverLocation nearest = driverAt(1L, 17.3900, 78.4867); // ~0.55 km
		DriverLocation medium = driverAt(2L, 17.4100, 78.4867);  // ~2.78 km
		DriverLocation tooFar = driverAt(3L, 17.4800, 78.4867);  // ~10.56 km
		DriverLocation missingCoords = driverAt(4L, null, 78.4867);

		when(locationRepository.findByOnlineTrueAndAvailableTrue())
				.thenReturn(List.of(medium, tooFar, missingCoords, nearest));

		List<DriverLocation> nearby = rideRequestService.findNearbyDrivers(17.3850, 78.4867);

		assertThat(nearby).extracting(DriverLocation::getDriverId).containsExactly(1L, 2L);
	}

	@Test
	@DisplayName("Should validate coordinates and accept SEARCHING request only once")
	void validateCoordinatesAndAcceptRequest() {
		assertThatThrownBy(() -> rideRequestService.findNearbyDrivers(95.0, 78.0))
				.isInstanceOf(BusinessValidationException.class)
				.hasMessageContaining("latitude");

		assertThatThrownBy(() -> rideRequestService.updateDriverLocation(1L, 17.0, 200.0, true, true))
				.isInstanceOf(BusinessValidationException.class)
				.hasMessageContaining("longitude");

		RideRequest searching = new RideRequest();
		ReflectionTestUtils.setField(searching, "id", 50L);
		searching.setStatus("SEARCHING");
		searching.setOtp("7788");
		when(requestRepository.findById(50L)).thenReturn(Optional.of(searching));
		when(requestRepository.save(any(RideRequest.class))).thenAnswer(inv -> inv.getArgument(0));

		assertThatThrownBy(() -> rideRequestService.acceptRequest(50L, 101L, "0000"))
				.isInstanceOf(BusinessValidationException.class)
				.hasMessageContaining("Invalid OTP");

		RideRequest accepted = rideRequestService.acceptRequest(50L, 101L, "7788");
		assertThat(accepted.getStatus()).isEqualTo("DRIVER_ACCEPTED");
		assertThat(accepted.getAcceptedDriverId()).isEqualTo(101L);

		assertThatThrownBy(() -> rideRequestService.acceptRequest(50L, 102L))
				.isInstanceOf(BusinessConflictException.class)
				.hasMessage("Ride already accepted");

		when(requestRepository.findById(999L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> rideRequestService.acceptRequest(999L, 101L))
				.isInstanceOf(ResourceNotFoundException.class);

		when(locationRepository.findById(101L)).thenReturn(Optional.empty());
		rideRequestService.updateDriverLocation(101L, 17.3850, 78.4867, true, true);
		verify(locationRepository).save(any(DriverLocation.class));
	}
}
