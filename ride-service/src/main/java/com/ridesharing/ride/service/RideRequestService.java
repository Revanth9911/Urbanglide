package com.ridesharing.ride.service;

import com.ridesharing.ride.client.PaymentClient;
import com.ridesharing.ride.client.UserClient;
import com.ridesharing.ride.dto.UserProfileResponse;
import com.ridesharing.ride.entity.DriverLocation;
import com.ridesharing.ride.entity.RideRequest;
import com.ridesharing.ride.exception.BusinessConflictException;
import com.ridesharing.ride.exception.BusinessValidationException;
import com.ridesharing.ride.exception.ResourceNotFoundException;
import com.ridesharing.ride.repository.DriverLocationRepository;
import com.ridesharing.ride.repository.RideRequestRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class RideRequestService {

	private final RideRequestRepository requestRepository;
	private final DriverLocationRepository locationRepository;
	private final UserClient userClient;
	private final PaymentClient paymentClient;

	public RideRequestService(RideRequestRepository requestRepository, DriverLocationRepository locationRepository) {
		this(requestRepository, locationRepository, null, null);
	}

	public RideRequestService(RideRequestRepository requestRepository, DriverLocationRepository locationRepository,
			UserClient userClient) {
		this(requestRepository, locationRepository, userClient, null);
	}

	@Autowired
	public RideRequestService(RideRequestRepository requestRepository, DriverLocationRepository locationRepository,
			UserClient userClient, PaymentClient paymentClient) {

		this.requestRepository = requestRepository;
		this.locationRepository = locationRepository;
		this.userClient = userClient;
		this.paymentClient = paymentClient;
	}
	
	// CREATE INSTANT RIDE REQUEST
	public RideRequest createRequest(Long passengerId, RideRequest request) {
		if (passengerId == null || passengerId <= 0) {
			throw new BusinessValidationException("Passenger ID must be positive");
		}
		if (request == null) {
			throw new BusinessValidationException("Ride request is required");
		}
		validateCoordinates(request.getPickupLatitude(), request.getPickupLongitude(), "Pickup");
		validateCoordinates(request.getDestinationLatitude(), request.getDestinationLongitude(), "Destination");

		request.setPassengerId(passengerId);

		request.setStatus("SEARCHING");

		request.setAcceptedDriverId(null);

		if (request.getOtp() == null || request.getOtp().isBlank()) {
			request.setOtp(String.valueOf(ThreadLocalRandom.current().nextInt(1000, 10000)));
		}

		if (request.getVehicleType() == null || request.getVehicleType().isBlank()) {
			request.setVehicleType("BIKE");
		}

		if ((request.getPassengerName() == null || request.getPassengerName().isBlank()) && userClient != null) {
			try {
				UserProfileResponse profile = userClient.getUserProfileById(passengerId);
				if (profile == null) {
					profile = userClient.getMyProfile();
				}
				if (profile != null) {
					request.setPassengerName(profile.getName());
					request.setPassengerPhone(profile.getPhone());
				}
			} catch (Exception ignored) {
				try {
					UserProfileResponse me = userClient.getMyProfile();
					if (me != null) {
						request.setPassengerName(me.getName());
						request.setPassengerPhone(me.getPhone());
					}
				} catch (Exception ignored2) {
				}
			}
		}

		if (request.getCreatedAt() == null) {
			request.setCreatedAt(LocalDateTime.now());
		}

		if (request.getPaymentMethod() == null || request.getPaymentMethod().isBlank()) {
			request.setPaymentMethod("CASH");
		}
		if (request.getPaymentStatus() == null || request.getPaymentStatus().isBlank()) {
			request.setPaymentStatus("CASH".equalsIgnoreCase(request.getPaymentMethod()) ? "CASH_ON_RIDE" : "PENDING");
		}

		RideRequest saved = requestRepository.save(request);
		if (paymentClient != null && saved.getPaymentTransactionId() != null) {
			try {
				paymentClient.linkReference(saved.getPaymentTransactionId(), "INSTANT_RIDE", saved.getId());
			} catch (Exception ignored) {
			}
		}
		return saved;
	}

	// UPDATE DRIVER LOCATION
	public void updateDriverLocation(Long driverId, Double latitude, Double longitude, Boolean online,
			Boolean available) {
		if (driverId == null || driverId <= 0) {
			throw new BusinessValidationException("Driver ID must be positive");
		}
		validateCoordinates(latitude, longitude, "Driver");

		DriverLocation location = locationRepository.findById(driverId).orElseGet(DriverLocation::new);

		location.setDriverId(driverId);
		location.setLatitude(latitude);
		location.setLongitude(longitude);
		location.setOnline(online);
		location.setAvailable(available);
		location.setUpdatedAt(LocalDateTime.now());

		locationRepository.save(location);
	}

	// GET SEARCHING REQUESTS (OTP hidden from drivers until passenger confirms)
	public List<RideRequest> getSearchingRequests() {
		return requestRepository.findByStatus("SEARCHING").stream().map(this::copyWithoutOtp).toList();
	}

	// GET PASSENGER REQUESTS
	public List<RideRequest> getRequestsByPassenger(Long passengerId) {
		if (passengerId == null || passengerId <= 0) {
			throw new BusinessValidationException("Passenger ID must be positive");
		}
		return requestRepository.findByPassengerIdOrderByCreatedAtDesc(passengerId);
	}

	// GET DRIVER ACCEPTED REQUESTS
	public List<RideRequest> getRequestsByDriver(Long driverId) {
		if (driverId == null || driverId <= 0) {
			throw new BusinessValidationException("Driver ID must be positive");
		}
		return requestRepository.findByAcceptedDriverIdOrderByCreatedAtDesc(driverId);
	}

	// FIND NEARBY DRIVERS
	public List<DriverLocation> findNearbyDrivers(double latitude, double longitude) {
		validateCoordinates(latitude, longitude, "Search");

		return locationRepository.findByOnlineTrueAndAvailableTrue().stream().filter(driver -> {

			if (driver.getLatitude() == null || driver.getLongitude() == null) {

				return false;
			}

			double distance = calculateDistance(latitude, longitude, driver.getLatitude(), driver.getLongitude());

			return distance <= 5.0;
		}).sorted(Comparator.comparingDouble(
				driver -> calculateDistance(latitude, longitude, driver.getLatitude(), driver.getLongitude())))
				.toList();
	}

	// ACCEPT REQUEST
	@Transactional
	public RideRequest acceptRequest(Long requestId, Long driverId) {
		return acceptRequest(requestId, driverId, null);
	}

	@Transactional
	public RideRequest acceptRequest(Long requestId, Long driverId, String otp) {
		if (driverId == null || driverId <= 0) {
			throw new BusinessValidationException("Driver ID must be positive");
		}

		RideRequest request = requestRepository.findById(requestId)
				.orElseThrow(() -> new ResourceNotFoundException("Ride request not found"));


		if (!"SEARCHING".equalsIgnoreCase(request.getStatus())) {

			throw new BusinessConflictException("Ride already accepted");
		}

		if (request.getOtp() != null && !request.getOtp().isBlank()) {
			if (otp == null || !otp.trim().equals(request.getOtp())) {
				throw new BusinessValidationException("Invalid OTP. Please ask the passenger for their 4-digit ride OTP.");
			}
		}

		request.setAcceptedDriverId(driverId);

		request.setStatus("DRIVER_ACCEPTED");

		if (userClient != null) {
			try {
				UserProfileResponse driver = userClient.getUserProfile(driverId);
				if (driver != null) {
					request.setAcceptedDriverName(driver.getName());
					request.setAcceptedDriverPhone(driver.getPhone());
					String vehicle = ((driver.getVehicleModel() != null ? driver.getVehicleModel() : "")
							+ (driver.getVehicleNumber() != null ? " (" + driver.getVehicleNumber() + ")" : "")).trim();
					if (!vehicle.isEmpty()) {
						request.setAcceptedVehicleInfo(vehicle);
					}
				}
			} catch (Exception ignored) {
			}
		}

		return requestRepository.save(request);
	}

	@Transactional
	public RideRequest updateStatus(Long requestId, String status) {
		if (status == null || status.isBlank()) {
			throw new BusinessValidationException("Status is required");
		}
		String normalized = status.trim().toUpperCase();
		if (!"ONGOING".equals(normalized) && !"COMPLETED".equals(normalized) && !"CANCELLED".equals(normalized)) {
			throw new BusinessValidationException("Status must be ONGOING, COMPLETED, or CANCELLED");
		}

		RideRequest request = requestRepository.findById(requestId)
				.orElseThrow(() -> new ResourceNotFoundException("Ride request not found"));
		request.setStatus(normalized);
		if ("CANCELLED".equals(normalized) && request.getPaymentTransactionId() != null
				&& "PAID".equalsIgnoreCase(request.getPaymentStatus()) && paymentClient != null) {
			try {
				paymentClient.refundTransaction(request.getPaymentTransactionId(), "Instant ride cancelled");
				request.setPaymentStatus("REFUNDED");
			} catch (Exception ignored) {
			}
		}
		return requestRepository.save(request);
	}

	private void validateCoordinates(Double latitude, Double longitude, String prefix) {
		if (latitude == null || latitude < -90.0 || latitude > 90.0) {
			throw new BusinessValidationException(prefix + " latitude must be between -90 and 90");
		}
		if (longitude == null || longitude < -180.0 || longitude > 180.0) {
			throw new BusinessValidationException(prefix + " longitude must be between -180 and 180");
		}
	}

	// HAVERSINE DISTANCE

	private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {

		final int R = 6371;

		double dLat = Math.toRadians(lat2 - lat1);

		double dLon = Math.toRadians(lon2 - lon1);

		double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(lat1))
				* Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);

		double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

		return R * c;
	}

	private RideRequest copyWithoutOtp(RideRequest src) {
		RideRequest copy = new RideRequest();
		copy.setId(src.getId());
		copy.setPassengerId(src.getPassengerId());
		copy.setPassengerName(src.getPassengerName());
		copy.setPassengerPhone(src.getPassengerPhone());
		copy.setPickupLatitude(src.getPickupLatitude());
		copy.setPickupLongitude(src.getPickupLongitude());
		copy.setDestinationLatitude(src.getDestinationLatitude());
		copy.setDestinationLongitude(src.getDestinationLongitude());
		copy.setPickupAddress(src.getPickupAddress());
		copy.setDropAddress(src.getDropAddress());
		copy.setVehicleType(src.getVehicleType());
		copy.setDistanceKm(src.getDistanceKm());
		copy.setEstimatedFare(src.getEstimatedFare());
		copy.setStatus(src.getStatus());
		copy.setAcceptedDriverId(src.getAcceptedDriverId());
		copy.setAcceptedDriverName(src.getAcceptedDriverName());
		copy.setAcceptedDriverPhone(src.getAcceptedDriverPhone());
		copy.setAcceptedVehicleInfo(src.getAcceptedVehicleInfo());
		copy.setPaymentTransactionId(src.getPaymentTransactionId());
		copy.setPaymentMethod(src.getPaymentMethod());
		copy.setPaymentStatus(src.getPaymentStatus());
		copy.setCreatedAt(src.getCreatedAt());
		return copy;
	}
}