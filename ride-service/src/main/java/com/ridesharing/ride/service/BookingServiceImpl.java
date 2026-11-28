package com.ridesharing.ride.service;

import com.ridesharing.ride.client.PaymentClient;
import com.ridesharing.ride.client.UserClient;
import com.ridesharing.ride.dto.BookingRequest;
import com.ridesharing.ride.dto.DriverBookingResponse;
import com.ridesharing.ride.dto.UserProfileResponse;
import com.ridesharing.ride.entity.Booking;
import com.ridesharing.ride.entity.Ride;
import com.ridesharing.ride.exception.BusinessConflictException;
import com.ridesharing.ride.exception.BusinessValidationException;
import com.ridesharing.ride.exception.ResourceNotFoundException;
import com.ridesharing.ride.repository.BookingRepository;
import com.ridesharing.ride.repository.RideRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class BookingServiceImpl implements BookingService {

	private final BookingRepository bookingRepository;
	private final RideRepository rideRepository;
	private final UserClient userClient;
	private final PaymentClient paymentClient;

	public BookingServiceImpl(BookingRepository bookingRepository, RideRepository rideRepository,
			UserClient userClient) {
		this(bookingRepository, rideRepository, userClient, null);
	}

	@Autowired
	public BookingServiceImpl(BookingRepository bookingRepository, RideRepository rideRepository,
			UserClient userClient, PaymentClient paymentClient) {
		this.bookingRepository = bookingRepository;
		this.rideRepository = rideRepository;
		this.userClient = userClient;
		this.paymentClient = paymentClient;
	}

	// =========================================================
	// CREATE BOOKING
	// =========================================================

	@Override
	@Transactional
	public Booking createBooking(BookingRequest request) {

		System.out.println("========================================");
		System.out.println("CREATING BOOKING");

		if (request == null) {
			throw new BusinessValidationException("Booking request is required");
		}

		if (request.getRideId() == null) {
			throw new BusinessValidationException("Ride ID is required");
		}

		if (request.getPassengerId() == null) {
			throw new BusinessValidationException("Passenger ID is required");
		}

		if (request.getSeatsBooked() == null || request.getSeatsBooked() <= 0) {
			throw new BusinessValidationException("Seats booked must be greater than zero");
		}

		// -----------------------------------------------------
		// GET RIDE
		// -----------------------------------------------------

		Ride ride = rideRepository.findById(request.getRideId())
				.orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

		System.out.println("Ride ID: " + ride.getId());

		System.out.println("Available seats: " + ride.getAvailableSeats());

		// -----------------------------------------------------
		// CHECK RIDE STATUS
		// -----------------------------------------------------

		if (ride.getStatus() == null) {
			throw new BusinessValidationException("Ride status is invalid");
		}

		if (!"AVAILABLE".equalsIgnoreCase(ride.getStatus())) {
			throw new BusinessConflictException("This ride is not available for booking");
		}

		// -----------------------------------------------------
		// CHECK AVAILABLE SEATS
		// -----------------------------------------------------

		if (ride.getAvailableSeats() == null || ride.getAvailableSeats() <= 0) {
			throw new BusinessConflictException("No seats available");
		}

		if (request.getSeatsBooked() > ride.getAvailableSeats()) {
			throw new BusinessValidationException("Only " + ride.getAvailableSeats() + " seat(s) are available");
		}

		// -----------------------------------------------------
		// CHECK DUPLICATE PENDING BOOKING
		// -----------------------------------------------------

		boolean pendingExists = bookingRepository.existsByRideIdAndPassengerIdAndStatus(request.getRideId(),
				request.getPassengerId(), "PENDING");

		if (pendingExists) {
			throw new BusinessConflictException("You already have a pending booking request for this ride");
		}

		// -----------------------------------------------------
		// CHECK DUPLICATE CONFIRMED BOOKING
		// -----------------------------------------------------

		boolean confirmedExists = bookingRepository.existsByRideIdAndPassengerIdAndStatus(request.getRideId(),
				request.getPassengerId(), "CONFIRMED");

		if (confirmedExists) {
			throw new BusinessConflictException("You already have a confirmed booking for this ride");
		}

		// -----------------------------------------------------
		// CALCULATE PRICE
		// -----------------------------------------------------

		if (ride.getPrice() == null || ride.getPrice() < 0) {
			throw new BusinessValidationException("Ride price is invalid");
		}

		double totalPrice = ride.getPrice() * request.getSeatsBooked();

		// -----------------------------------------------------
		// CREATE PENDING BOOKING
		// -----------------------------------------------------

		Booking booking = new Booking();

		booking.setRideId(request.getRideId());

		booking.setPassengerId(request.getPassengerId());

		booking.setSeatsBooked(request.getSeatsBooked());

		booking.setTotalPrice(totalPrice);

		/*
		 * IMPORTANT:
		 *
		 * Seats are NOT deducted here.
		 *
		 * They are deducted only when the driver accepts.
		 */
		booking.setStatus("PENDING");
		booking.setOtp(String.valueOf(ThreadLocalRandom.current().nextInt(1000, 10000)));
		booking.setPaymentTransactionId(request.getPaymentTransactionId());
		booking.setPaymentMethod(
				request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()
						? request.getPaymentMethod().trim().toUpperCase()
						: "CASH");
		booking.setPaymentStatus(
				request.getPaymentStatus() != null && !request.getPaymentStatus().isBlank()
						? request.getPaymentStatus().trim().toUpperCase()
						: "CASH".equals(booking.getPaymentMethod()) ? "CASH_ON_RIDE" : "PENDING");

		Booking savedBooking = bookingRepository.save(booking);
		if (paymentClient != null && savedBooking.getPaymentTransactionId() != null) {
			try {
				paymentClient.linkReference(savedBooking.getPaymentTransactionId(), "BOOKING", savedBooking.getId());
			} catch (Exception ignored) {
			}
		}

		System.out.println("Booking created successfully");

		System.out.println("Booking ID: " + savedBooking.getId());

		System.out.println("Booking status: " + savedBooking.getStatus());

		System.out.println("========================================");

		return savedBooking;
	}

	// =========================================================
	// GET BOOKING BY ID
	// =========================================================

	@Override
	public Booking getBookingById(Long id) {

		return bookingRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
	}

	// =========================================================
	// GET BOOKINGS BY PASSENGER
	// =========================================================

	@Override
	public List<Booking> getBookingsByPassenger(Long passengerId) {

		return bookingRepository.findByPassengerId(passengerId);
	}

	// =========================================================
	// GET CURRENT PASSENGER BOOKINGS
	// =========================================================

	@Override
	public List<Booking> getBookingsByCurrentPassenger() {

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		if (authentication == null || !authentication.isAuthenticated()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is not authenticated");
		}

		UserProfileResponse user = userClient.getMyProfile();

		if (user == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User profile not found");
		}

		if (!"PASSENGER".equalsIgnoreCase(user.getRole())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only passengers can view passenger bookings");
		}

		Long passengerId = user.getId();

		return bookingRepository.findByPassengerId(passengerId);
	}

	// =========================================================
	// GET BOOKINGS BY RIDE
	// =========================================================

	@Override
	public List<Booking> getBookingsByRide(Long rideId) {

		return bookingRepository.findByRideId(rideId);
	}

	// =========================================================
	// GET BOOKINGS BY DRIVER
	// =========================================================

	@Override
	public List<DriverBookingResponse> getBookingsByDriver() {

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		if (authentication == null || !authentication.isAuthenticated()) {

			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is not authenticated");
		}

		UserProfileResponse user = userClient.getMyProfile();

		if (user == null) {

			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User profile not found");
		}

		if (!"DRIVER".equalsIgnoreCase(user.getRole())) {

			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only drivers can view driver bookings");
		}

		// IMPORTANT:
		// Ride.driverId stores authUserId
		Long driverId = user.getAuthUserId();

		System.out.println("DRIVER AUTH USER ID = " + driverId);

		List<Ride> driverRides = rideRepository.findByDriverId(driverId);

		if (driverRides.isEmpty()) {

			System.out.println("No rides found for driver");

			return List.of();
		}

		List<Long> rideIds = driverRides.stream().map(Ride::getId).toList();
		java.util.Map<Long, Ride> ridesById = driverRides.stream()
				.collect(java.util.stream.Collectors.toMap(Ride::getId, r -> r, (a, b) -> a));

		System.out.println("DRIVER RIDE IDS = " + rideIds);

		List<Booking> bookings = bookingRepository.findByRideIdIn(rideIds);

		System.out.println("TOTAL DRIVER BOOKINGS = " + bookings.size());

		return bookings.stream().map(booking -> {

			String passengerName = "Passenger";
			String passengerPhone = null;
			String passengerGender = null;
			String passengerProfileImage = null;
			Double passengerRating = null;

			Long passengerProfileId = booking.getPassengerId();

			try {

				UserProfileResponse passenger = null;
				try {
					passenger = userClient.getUserProfileById(passengerProfileId);
				} catch (Exception primaryEx) {
					passenger = userClient.getUserProfile(passengerProfileId);
				}

				if (passenger == null) {
					passenger = userClient.getUserProfile(passengerProfileId);
				}

				if (passenger != null) {

					if (passenger.getName() != null && !passenger.getName().isBlank()) {

						passengerName = passenger.getName();
					}
					passengerPhone = passenger.getPhone();
					passengerGender = passenger.getGender();
					passengerProfileImage = passenger.getProfileImage();
					passengerRating = passenger.getRating();
				}

			} catch (Exception e) {

				System.out.println("PASSENGER PROFILE LOOKUP FAILED: " + e.getMessage());
			}

			Ride ride = ridesById.get(booking.getRideId());

			DriverBookingResponse dto = new DriverBookingResponse(
					booking.getId(),
					booking.getRideId(),
					booking.getPassengerId(),
					passengerName,
					passengerPhone,
					passengerGender,
					passengerProfileImage,
					passengerRating,
					ride != null ? ride.getPickupLocation() : null,
					ride != null ? ride.getDropLocation() : null,
					ride != null ? ride.getRideDate() : null,
					ride != null ? ride.getRideTime() : null,
					booking.getSeatsBooked(),
					booking.getTotalPrice(),
					booking.getStatus());
			dto.setPaymentMethod(booking.getPaymentMethod());
			dto.setPaymentStatus(booking.getPaymentStatus());
			return dto;

		}).toList();
	}
	// =========================================================
	// ACCEPT BOOKING
	// =========================================================

	@Override
	@Transactional
	public Booking acceptBooking(Long id) {
		return acceptBooking(id, null);
	}

	@Override
	@Transactional
	public Booking acceptBooking(Long id, String otp) {

		System.out.println("========================================");
		System.out.println("DRIVER ACCEPTING BOOKING: " + id);

		// -----------------------------------------------------
		// FIND BOOKING
		// -----------------------------------------------------

		Booking booking = bookingRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

		// -----------------------------------------------------
		// CHECK BOOKING STATUS
		// -----------------------------------------------------

		if (!"PENDING".equalsIgnoreCase(booking.getStatus())) {
			throw new BusinessConflictException("Only pending bookings can be accepted");
		}

		// -----------------------------------------------------
		// VERIFY PASSENGER OTP BEFORE CONFIRMING
		// -----------------------------------------------------

		if (booking.getOtp() != null && !booking.getOtp().isBlank()) {
			if (otp == null || !otp.trim().equals(booking.getOtp())) {
				throw new BusinessValidationException("Invalid OTP. Please ask the passenger for their 4-digit ride OTP.");
			}
		}

		// -----------------------------------------------------
		// LOCK RIDE ROW
		// -----------------------------------------------------

		/*
		 * IMPORTANT:
		 *
		 * Use findByIdForUpdate() instead of findById().
		 *
		 * This prevents two acceptance requests from simultaneously consuming the same
		 * seats.
		 */

		Ride ride = rideRepository.findByIdForUpdate(booking.getRideId())
				.orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

		System.out.println("Available seats before acceptance: " + ride.getAvailableSeats());

		// -----------------------------------------------------
		// CHECK SEATS
		// -----------------------------------------------------

		if (ride.getAvailableSeats() == null || ride.getAvailableSeats() <= 0) {
			throw new BusinessConflictException("No seats available for this booking");
		}

		if (booking.getSeatsBooked() == null || booking.getSeatsBooked() <= 0) {
			throw new BusinessValidationException("Invalid number of seats requested");
		}

		if (booking.getSeatsBooked() > ride.getAvailableSeats()) {
			throw new BusinessConflictException("Not enough seats available");
		}

		// -----------------------------------------------------
		// DECREASE AVAILABLE SEATS
		// -----------------------------------------------------

		int remainingSeats = ride.getAvailableSeats() - booking.getSeatsBooked();

		ride.setAvailableSeats(remainingSeats);

		// -----------------------------------------------------
		// AUTOMATIC RIDE STATUS
		// -----------------------------------------------------

		if (remainingSeats == 0) {

			ride.setStatus("FULL");

		} else {

			ride.setStatus("AVAILABLE");
		}

		// -----------------------------------------------------
		// SAVE RIDE
		// -----------------------------------------------------

		rideRepository.save(ride);

		// -----------------------------------------------------
		// CONFIRM BOOKING
		// -----------------------------------------------------

		booking.setStatus("CONFIRMED");

		Booking updatedBooking = bookingRepository.save(booking);

		System.out.println("Booking accepted successfully");

		System.out.println("Booking status: " + updatedBooking.getStatus());

		System.out.println("Seats booked: " + booking.getSeatsBooked());

		System.out.println("Ride available seats after acceptance: " + ride.getAvailableSeats());

		System.out.println("Ride status after acceptance: " + ride.getStatus());

		System.out.println("========================================");

		return updatedBooking;
	}

	// =========================================================
	// REJECT BOOKING
	// =========================================================

	@Override
	@Transactional
	public Booking rejectBooking(Long id) {

		Booking booking = bookingRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

		if (!"PENDING".equalsIgnoreCase(booking.getStatus())) {
			throw new BusinessConflictException("Only pending bookings can be rejected");
		}

		/*
		 * Since this booking was only PENDING, it never consumed seats.
		 */
		booking.setStatus("REJECTED");
		triggerRefundIfApplicable(booking, "Driver rejected booking");

		return bookingRepository.save(booking);
	}

	// =========================================================
	// CANCEL BOOKING
	// =========================================================

	@Override
	@Transactional
	public Booking cancelBooking(Long id) {

		Booking booking = bookingRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

		String currentStatus = booking.getStatus();

		// -----------------------------------------------------
		// ALREADY CANCELLED
		// -----------------------------------------------------

		if ("CANCELLED".equalsIgnoreCase(currentStatus)) {
			throw new BusinessConflictException("Booking is already cancelled");
		}

		// -----------------------------------------------------
		// REJECTED BOOKING
		// -----------------------------------------------------

		if ("REJECTED".equalsIgnoreCase(currentStatus)) {
			throw new BusinessConflictException("Rejected booking cannot be cancelled");
		}

		// -----------------------------------------------------
		// CONFIRMED BOOKING
		// -----------------------------------------------------

		if ("CONFIRMED".equalsIgnoreCase(currentStatus)) {

			/*
			 * Lock ride before returning seats.
			 */

			Ride ride = rideRepository.findByIdForUpdate(booking.getRideId())
					.orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

			int currentSeats = ride.getAvailableSeats() == null ? 0 : ride.getAvailableSeats();

			int restoredSeats = currentSeats + booking.getSeatsBooked();

			ride.setAvailableSeats(restoredSeats);

			/*
			 * If seats become available again, make the ride AVAILABLE.
			 */

			if (restoredSeats > 0) {
				ride.setStatus("AVAILABLE");
			}

			rideRepository.save(ride);

			System.out.println("Seats returned to ride: " + booking.getSeatsBooked());
		}

		// -----------------------------------------------------
		// CANCEL
		// -----------------------------------------------------

		booking.setStatus("CANCELLED");
		triggerRefundIfApplicable(booking, "Booking cancelled");

		Booking updatedBooking = bookingRepository.save(booking);

		System.out.println("Booking cancelled successfully");

		return updatedBooking;
	}

	private void triggerRefundIfApplicable(Booking booking, String reason) {
		if (booking.getPaymentTransactionId() != null && "PAID".equalsIgnoreCase(booking.getPaymentStatus())) {
			if (paymentClient != null) {
				try {
					paymentClient.refundTransaction(booking.getPaymentTransactionId(), reason);
					booking.setPaymentStatus("REFUNDED");
				} catch (Exception e) {
					System.out.println("PAYMENT REFUND WARNING: " + e.getMessage());
				}
			}
		} else if ("CASH_ON_RIDE".equalsIgnoreCase(booking.getPaymentStatus())
				|| "CREATED".equalsIgnoreCase(booking.getPaymentStatus())) {
			booking.setPaymentStatus("CANCELLED");
		}
	}
}