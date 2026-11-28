package com.ridesharing.ride.controller;

import com.ridesharing.ride.dto.BookingRequest;
import com.ridesharing.ride.dto.DriverBookingResponse;
import com.ridesharing.ride.entity.Booking;
import com.ridesharing.ride.service.BookingService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@Validated
public class BookingController {

	private final BookingService bookingService;

	public BookingController(BookingService bookingService) {
		this.bookingService = bookingService;
	}

	// =========================================================
	// CREATE BOOKING
	// =========================================================

	@PostMapping
	public Booking createBooking(@Valid @RequestBody BookingRequest request) {

		return bookingService.createBooking(request);
	}

	// =========================================================
	// GET CURRENT DRIVER BOOKINGS
	// =========================================================

	@GetMapping("/driver")
	public List<DriverBookingResponse> getDriverBookings() {

		return bookingService.getBookingsByDriver();
	}

	// =========================================================
	// GET CURRENT PASSENGER BOOKINGS
	// =========================================================

	@GetMapping("/passenger")
	public List<Booking> getMyPassengerBookings() {

		return bookingService.getBookingsByCurrentPassenger();
	}

	// =========================================================
	// GET BOOKINGS BY RIDE
	// =========================================================

	@GetMapping("/ride/{rideId}")
	public List<Booking> getRideBookings(@PathVariable @Positive(message = "Ride ID must be positive") Long rideId) {

		return bookingService.getBookingsByRide(rideId);
	}

	// =========================================================
	// GET BOOKING BY ID
	// =========================================================

	@GetMapping("/{id}")
	public Booking getBooking(@PathVariable @Positive(message = "Booking ID must be positive") Long id) {

		return bookingService.getBookingById(id);
	}

	// =========================================================
	// ACCEPT BOOKING
	// =========================================================

	@PutMapping("/{id}/accept")
	public Booking acceptBooking(@PathVariable @Positive(message = "Booking ID must be positive") Long id,
			@RequestParam(required = false) String otp) {

		return bookingService.acceptBooking(id, otp);
	}

	// =========================================================
	// REJECT BOOKING
	// =========================================================

	@PutMapping("/{id}/reject")
	public Booking rejectBooking(@PathVariable @Positive(message = "Booking ID must be positive") Long id) {

		return bookingService.rejectBooking(id);
	}

	// =========================================================
	// CANCEL BOOKING
	// =========================================================

	@PutMapping("/{id}/cancel")
	public Booking cancelBooking(@PathVariable @Positive(message = "Booking ID must be positive") Long id) {

		return bookingService.cancelBooking(id);
	}
}