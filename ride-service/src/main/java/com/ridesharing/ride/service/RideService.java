package com.ridesharing.ride.service;

import com.ridesharing.ride.client.UserClient;
import com.ridesharing.ride.dto.UserProfileResponse;
import com.ridesharing.ride.entity.Ride;
import com.ridesharing.ride.repository.RideRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class RideService {

	private final RideRepository rideRepository;
	private final UserClient userClient;

	public RideService(RideRepository rideRepository, UserClient userClient) {
		this.rideRepository = rideRepository;
		this.userClient = userClient;
	}

	// =========================================================
	// CREATE RIDE
	// =========================================================

	public Ride createRide(Ride ride) {

		UserProfileResponse currentUser = userClient.getMyProfile();

		if (currentUser == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User profile not found");
		}

		if (!"DRIVER".equalsIgnoreCase(currentUser.getRole())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only drivers can create rides");
		}

		if (ride.getDriverId() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Driver ID is required");
		}

		if (!ride.getDriverId().equals(currentUser.getAuthUserId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only create rides for yourself");
		}

		if (ride.getAvailableSeats() == null || ride.getAvailableSeats() <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Available seats must be greater than zero");
		}

		if (ride.getPrice() == null || ride.getPrice() <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero");
		}

		if (ride.getStatus() == null || ride.getStatus().isBlank()) {
			ride.setStatus("AVAILABLE");
		}

		return rideRepository.save(ride);
	}

	// =========================================================
	// GET ALL RIDES
	// =========================================================

	public List<Ride> getAllRides() {

		return rideRepository.findAll();
	}

	// =========================================================
	// GET RIDE BY ID
	// =========================================================

	public Ride getRideById(Long id) {

		return rideRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ride not found"));
	}

	// =========================================================
	// GET RIDES BY DRIVER
	// =========================================================

	public List<Ride> getRidesByDriver(Long driverId) {

		return rideRepository.findByDriverId(driverId);
	}

	// =========================================================
	// GET RIDES BY STATUS
	// =========================================================

	public List<Ride> getRidesByStatus(String status) {

		return rideRepository.findByStatus(status);
	}

	// =========================================================
	// SEARCH RIDES
	// =========================================================

	public List<Ride> searchRides(String pickupLocation, String dropLocation) {

		return rideRepository.findByPickupLocationAndDropLocation(pickupLocation, dropLocation);
	}

	public Ride updateRide(Long id, Ride updatedRide) {

		Ride existingRide = getRideById(id);

		UserProfileResponse currentUser = userClient.getMyProfile();

		if (currentUser == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User profile not found");
		}

		if (!"DRIVER".equalsIgnoreCase(currentUser.getRole())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only drivers can update rides");
		}

		if (!existingRide.getDriverId().equals(currentUser.getAuthUserId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only update your own rides");
		}

		if (updatedRide.getPrice() == null || updatedRide.getPrice() <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero");
		}

		// -----------------------------------------------------
		// BASIC DETAILS
		// -----------------------------------------------------

		existingRide.setPickupLocation(updatedRide.getPickupLocation());

		existingRide.setDropLocation(updatedRide.getDropLocation());

		existingRide.setRideDate(updatedRide.getRideDate());

		existingRide.setRideTime(updatedRide.getRideTime());

		existingRide.setPrice(updatedRide.getPrice());

		// -----------------------------------------------------
		// AVAILABLE SEATS
		// -----------------------------------------------------

		/*
		 * IMPORTANT:
		 *
		 * Do NOT blindly allow the frontend to overwrite availableSeats.
		 *
		 * availableSeats is controlled by booking acceptance and cancellation.
		 *
		 * Therefore, we keep the existing database value here.
		 */

		if (existingRide.getAvailableSeats() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ride available seats are invalid");
		}

		// -----------------------------------------------------
		// STATUS
		// -----------------------------------------------------

		/*
		 * Do not allow the frontend to manually mark a ride AVAILABLE if there are zero
		 * seats.
		 */

		if (existingRide.getAvailableSeats() <= 0) {
			existingRide.setStatus("FULL");
		} else if (updatedRide.getStatus() != null && !updatedRide.getStatus().isBlank()) {

			existingRide.setStatus(updatedRide.getStatus());
		}

		return rideRepository.save(existingRide);
	}

	// =========================================================
	// DELETE RIDE
	// =========================================================

	public void deleteRide(Long id) {

		Ride ride = getRideById(id);

		UserProfileResponse currentUser = userClient.getMyProfile();

		if (currentUser == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User profile not found");
		}

		if (!"DRIVER".equalsIgnoreCase(currentUser.getRole())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only drivers can delete rides");
		}

		if (!ride.getDriverId().equals(currentUser.getAuthUserId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only delete your own rides");
		}

		rideRepository.delete(ride);
	}
}