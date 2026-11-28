package com.ridesharing.ride.controller;

import com.ridesharing.ride.entity.RideRequest;
import com.ridesharing.ride.service.RideRequestService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ride-requests")
@Validated
public class RideRequestController {

	private final RideRequestService service;

	public RideRequestController(RideRequestService service) {

		this.service = service;
	}
	
	// CREATE RIDE REQUEST
	@PostMapping
	public ResponseEntity<RideRequest> createRequest(@Valid @RequestBody RideRequest request,
			@RequestParam(required = false) @Positive(message = "Passenger ID must be positive") Long passengerId) {

		if (passengerId == null) {
			passengerId = 1L;
		}

		RideRequest saved = service.createRequest(passengerId, request);

		return ResponseEntity.ok(saved);
	}

	// DRIVER LOCATION
	@PutMapping("/driver-location")
	public ResponseEntity<String> updateDriverLocation(

			@RequestParam @Positive(message = "Driver ID must be positive") Long driverId,

			@RequestParam @DecimalMin(value = "-90.0", message = "Latitude must be >= -90") @DecimalMax(value = "90.0", message = "Latitude must be <= 90") Double latitude,

			@RequestParam @DecimalMin(value = "-180.0", message = "Longitude must be >= -180") @DecimalMax(value = "180.0", message = "Longitude must be <= 180") Double longitude,

			@RequestParam(defaultValue = "true") Boolean online,

			@RequestParam(defaultValue = "true") Boolean available) {

		service.updateDriverLocation(driverId, latitude, longitude, online, available);

		return ResponseEntity.ok("Location updated");
	}

	// SEARCHING REQUESTS
	@GetMapping("/searching")
	public ResponseEntity<List<RideRequest>> getSearchingRequests() {

		return ResponseEntity.ok(service.getSearchingRequests());
	}

	// PASSENGER RIDE REQUESTS
	@GetMapping("/passenger/{passengerId}")
	public ResponseEntity<List<RideRequest>> getPassengerRequests(
			@PathVariable @Positive(message = "Passenger ID must be positive") Long passengerId) {

		return ResponseEntity.ok(service.getRequestsByPassenger(passengerId));
	}

	// DRIVER ACCEPTED RIDE REQUESTS
	@GetMapping("/driver/{driverId}")
	public ResponseEntity<List<RideRequest>> getDriverRequests(
			@PathVariable @Positive(message = "Driver ID must be positive") Long driverId) {

		return ResponseEntity.ok(service.getRequestsByDriver(driverId));
	}

	// NEARBY DRIVERS
	@GetMapping("/nearby")
	public ResponseEntity<?> nearbyDrivers(

			@RequestParam @DecimalMin(value = "-90.0", message = "Latitude must be >= -90") @DecimalMax(value = "90.0", message = "Latitude must be <= 90") Double latitude,

			@RequestParam @DecimalMin(value = "-180.0", message = "Longitude must be >= -180") @DecimalMax(value = "180.0", message = "Longitude must be <= 180") Double longitude) {

		return ResponseEntity.ok(service.findNearbyDrivers(latitude, longitude));
	}

	// ACCEPT REQUEST
	@PostMapping("/{id}/accept")
	public ResponseEntity<RideRequest> accept(

			@PathVariable @Positive(message = "Request ID must be positive") Long id,

			@RequestParam @Positive(message = "Driver ID must be positive") Long driverId,

			@RequestParam(required = false) String otp) {

		return ResponseEntity.ok(service.acceptRequest(id, driverId, otp));
	}

	// UPDATE LIVE RIDE STATUS (ONGOING / COMPLETED / CANCELLED)
	@PostMapping("/{id}/status")
	public ResponseEntity<RideRequest> updateStatus(
			@PathVariable @Positive(message = "Request ID must be positive") Long id,
			@RequestParam String status) {

		return ResponseEntity.ok(service.updateStatus(id, status));
	}
}