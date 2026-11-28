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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

	@Mock
	private BookingRepository bookingRepository;

	@Mock
	private RideRepository rideRepository;

	@Mock
	private UserClient userClient;

	@Mock
	private PaymentClient paymentClient;

	@InjectMocks
	private BookingServiceImpl bookingService;

	@AfterEach
	void clearSecurityContext() {
		SecurityContextHolder.clearContext();
	}

	private Ride ride(Long id, int seats, double price, String status) {
		Ride ride = new Ride(101L, "CityA", "CityB", "2026-12-01", "09:00", seats, price, status);
		ReflectionTestUtils.setField(ride, "id", id);
		return ride;
	}

	@Test
	@DisplayName("Should create PENDING booking with total price and keep ride seats unchanged")
	void createBookingSuccess() {
		BookingRequest req = new BookingRequest();
		req.setRideId(1L);
		req.setPassengerId(20L);
		req.setSeatsBooked(2);

		Ride ride = ride(1L, 3, 250.0, "AVAILABLE");
		when(rideRepository.findById(1L)).thenReturn(Optional.of(ride));
		when(bookingRepository.existsByRideIdAndPassengerIdAndStatus(1L, 20L, "PENDING")).thenReturn(false);
		when(bookingRepository.existsByRideIdAndPassengerIdAndStatus(1L, 20L, "CONFIRMED")).thenReturn(false);
		when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
			Booking b = inv.getArgument(0);
			ReflectionTestUtils.setField(b, "id", 100L);
			return b;
		});

		Booking saved = bookingService.createBooking(req);

		assertThat(saved.getId()).isEqualTo(100L);
		assertThat(saved.getStatus()).isEqualTo("PENDING");
		assertThat(saved.getTotalPrice()).isEqualTo(500.0);
		assertThat(saved.getOtp()).matches("\\d{4}");
		assertThat(ride.getAvailableSeats()).isEqualTo(3);
	}

	@Test
	@DisplayName("Should reject invalid, unavailable, over-capacity, and duplicate bookings")
	void createBookingFailures() {
		assertThatThrownBy(() -> bookingService.createBooking(null))
				.isInstanceOf(BusinessValidationException.class);

		BookingRequest req = new BookingRequest();
		req.setRideId(1L);
		req.setPassengerId(20L);
		req.setSeatsBooked(4);

		when(rideRepository.findById(1L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> bookingService.createBooking(req))
				.isInstanceOf(ResourceNotFoundException.class);

		when(rideRepository.findById(1L)).thenReturn(Optional.of(ride(1L, 2, 100.0, "FULL")));
		assertThatThrownBy(() -> bookingService.createBooking(req))
				.isInstanceOf(BusinessConflictException.class);

		when(rideRepository.findById(1L)).thenReturn(Optional.of(ride(1L, 2, 100.0, "AVAILABLE")));
		assertThatThrownBy(() -> bookingService.createBooking(req))
				.isInstanceOf(BusinessValidationException.class)
				.hasMessage("Only 2 seat(s) are available");

		req.setSeatsBooked(1);
		when(bookingRepository.existsByRideIdAndPassengerIdAndStatus(1L, 20L, "PENDING")).thenReturn(true);
		assertThatThrownBy(() -> bookingService.createBooking(req))
				.isInstanceOf(BusinessConflictException.class)
				.hasMessageContaining("pending");

		when(bookingRepository.existsByRideIdAndPassengerIdAndStatus(1L, 20L, "PENDING")).thenReturn(false);
		when(bookingRepository.existsByRideIdAndPassengerIdAndStatus(1L, 20L, "CONFIRMED")).thenReturn(true);
		assertThatThrownBy(() -> bookingService.createBooking(req))
				.isInstanceOf(BusinessConflictException.class)
				.hasMessageContaining("confirmed");
	}

	@Test
	@DisplayName("Should accept PENDING booking, lock ride, deduct seats, and transition ride to FULL when 0 left")
	void acceptBookingTransitionsRideToFull() {
		Booking booking = new Booking(1L, 20L, 2, 500.0, "PENDING");
		ReflectionTestUtils.setField(booking, "id", 11L);
		booking.setOtp("4321");
		Ride ride = ride(1L, 2, 250.0, "AVAILABLE");

		when(bookingRepository.findById(11L)).thenReturn(Optional.of(booking));
		when(rideRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ride));
		when(rideRepository.save(any(Ride.class))).thenAnswer(inv -> inv.getArgument(0));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

		assertThatThrownBy(() -> bookingService.acceptBooking(11L, "9999"))
				.isInstanceOf(BusinessValidationException.class)
				.hasMessageContaining("Invalid OTP");

		Booking accepted = bookingService.acceptBooking(11L, "4321");

		assertThat(accepted.getStatus()).isEqualTo("CONFIRMED");
		assertThat(ride.getAvailableSeats()).isEqualTo(0);
		assertThat(ride.getStatus()).isEqualTo("FULL");
		verify(rideRepository).findByIdForUpdate(1L);
	}

	@Test
	@DisplayName("Should reject non-PENDING accept/reject and handle cancel for PENDING vs CONFIRMED")
	void rejectAndCancelBookingStateTransitions() {
		Booking pending = new Booking(1L, 20L, 1, 250.0, "PENDING");
		ReflectionTestUtils.setField(pending, "id", 12L);
		when(bookingRepository.findById(12L)).thenReturn(Optional.of(pending));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

		Booking rejected = bookingService.rejectBooking(12L);
		assertThat(rejected.getStatus()).isEqualTo("REJECTED");

		assertThatThrownBy(() -> bookingService.acceptBooking(12L))
				.isInstanceOf(BusinessConflictException.class);
		assertThatThrownBy(() -> bookingService.cancelBooking(12L))
				.isInstanceOf(BusinessConflictException.class)
				.hasMessage("Rejected booking cannot be cancelled");

		Booking confirmed = new Booking(1L, 20L, 2, 500.0, "CONFIRMED");
		ReflectionTestUtils.setField(confirmed, "id", 13L);
		Ride fullRide = ride(1L, 0, 250.0, "FULL");

		when(bookingRepository.findById(13L)).thenReturn(Optional.of(confirmed));
		when(rideRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(fullRide));

		Booking cancelled = bookingService.cancelBooking(13L);
		assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
		assertThat(fullRide.getAvailableSeats()).isEqualTo(2);
		assertThat(fullRide.getStatus()).isEqualTo("AVAILABLE");

		assertThatThrownBy(() -> bookingService.cancelBooking(13L))
				.isInstanceOf(BusinessConflictException.class)
				.hasMessage("Booking is already cancelled");
	}

	@Test
	@DisplayName("Should return driver bookings with passenger names and graceful fallback when lookup fails")
	void getBookingsByDriverResolvesAndFallsBackGracefully() {
		SecurityContextHolder.getContext()
				.setAuthentication(new UsernamePasswordAuthenticationToken("driver@example.com", null, List.of()));

		UserProfileResponse driver = new UserProfileResponse();
		driver.setAuthUserId(101L);
		driver.setRole("DRIVER");
		when(userClient.getMyProfile()).thenReturn(driver);

		Ride r = ride(1L, 3, 200.0, "AVAILABLE");
		when(rideRepository.findByDriverId(101L)).thenReturn(List.of(r));

		Booking b1 = new Booking(1L, 20L, 1, 200.0, "PENDING");
		ReflectionTestUtils.setField(b1, "id", 100L);
		Booking b2 = new Booking(1L, 21L, 2, 400.0, "CONFIRMED");
		ReflectionTestUtils.setField(b2, "id", 101L);
		when(bookingRepository.findByRideIdIn(List.of(1L))).thenReturn(List.of(b1, b2));

		UserProfileResponse passenger1 = new UserProfileResponse();
		passenger1.setId(20L);
		passenger1.setName("Bob Passenger");
		passenger1.setPhone("+919111222333");
		passenger1.setGender("Male");
		when(userClient.getUserProfileById(20L)).thenReturn(passenger1);
		when(userClient.getUserProfileById(21L)).thenThrow(new RuntimeException("Service unavailable"));
		when(userClient.getUserProfile(21L)).thenThrow(new RuntimeException("Service unavailable"));

		List<DriverBookingResponse> responses = bookingService.getBookingsByDriver();

		assertThat(responses).hasSize(2);
		assertThat(responses.get(0).getPassengerName()).isEqualTo("Bob Passenger");
		assertThat(responses.get(0).getPassengerPhone()).isEqualTo("+919111222333");
		assertThat(responses.get(0).getPickupLocation()).isEqualTo("CityA");
		assertThat(responses.get(0).getDropLocation()).isEqualTo("CityB");
		assertThat(responses.get(1).getPassengerName()).isEqualTo("Passenger");
	}

	@Test
	@DisplayName("Should enforce passenger and driver roles for current-user booking queries")
	void currentUserBookingQueriesRequireMatchingRoles() {
		SecurityContextHolder.clearContext();
		assertThatThrownBy(() -> bookingService.getBookingsByCurrentPassenger())
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.UNAUTHORIZED);

		SecurityContextHolder.getContext()
				.setAuthentication(new UsernamePasswordAuthenticationToken("driver@example.com", null, List.of()));
		UserProfileResponse driver = new UserProfileResponse();
		driver.setId(55L);
		driver.setRole("DRIVER");
		when(userClient.getMyProfile()).thenReturn(driver);

		assertThatThrownBy(() -> bookingService.getBookingsByCurrentPassenger())
				.isInstanceOf(ResponseStatusException.class)
				.extracting(e -> ((ResponseStatusException) e).getStatusCode())
				.isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	@DisplayName("Should trigger payment refund when a PAID booking is cancelled")
	void cancelPaidBookingTriggersRefund() {
		Booking paidBooking = new Booking(1L, 20L, 1, 450.0, "PENDING");
		ReflectionTestUtils.setField(paidBooking, "id", 88L);
		paidBooking.setPaymentTransactionId(501L);
		paidBooking.setPaymentMethod("UPI");
		paidBooking.setPaymentStatus("PAID");

		when(bookingRepository.findById(88L)).thenReturn(Optional.of(paidBooking));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

		Booking cancelled = bookingService.cancelBooking(88L);

		assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
		assertThat(cancelled.getPaymentStatus()).isEqualTo("REFUNDED");
		verify(paymentClient).refundTransaction(501L, "Booking cancelled");
	}
}
