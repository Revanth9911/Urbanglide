package com.ridesharing.ride.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDateTime;

@Entity
@Table(name = "ride_requests")
public class RideRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long passengerId;

	@NotNull(message = "Pickup latitude is required")
	@DecimalMin(value = "-90.0", message = "Pickup latitude must be >= -90")
	@DecimalMax(value = "90.0", message = "Pickup latitude must be <= 90")
	private Double pickupLatitude;

	@NotNull(message = "Pickup longitude is required")
	@DecimalMin(value = "-180.0", message = "Pickup longitude must be >= -180")
	@DecimalMax(value = "180.0", message = "Pickup longitude must be <= 180")
	private Double pickupLongitude;

	@NotNull(message = "Destination latitude is required")
	@DecimalMin(value = "-90.0", message = "Destination latitude must be >= -90")
	@DecimalMax(value = "90.0", message = "Destination latitude must be <= 90")
	private Double destinationLatitude;

	@NotNull(message = "Destination longitude is required")
	@DecimalMin(value = "-180.0", message = "Destination longitude must be >= -180")
	@DecimalMax(value = "180.0", message = "Destination longitude must be <= 180")
	private Double destinationLongitude;

	@PositiveOrZero(message = "Distance must be zero or positive")
	private Double distanceKm;

	@PositiveOrZero(message = "Estimated fare must be zero or positive")
	private Double estimatedFare;

	private String status;

	private Long acceptedDriverId;

	private String passengerName;

	private String passengerPhone;

	private String pickupAddress;

	private String dropAddress;

	private String vehicleType;

	private String otp;

	private String acceptedDriverName;

	private String acceptedDriverPhone;

	private String acceptedVehicleInfo;

	private Long paymentTransactionId;

	private String paymentMethod;

	private String paymentStatus;

	private LocalDateTime createdAt;

	public RideRequest() {
	}

	@PrePersist
	public void prePersist() {

		if (createdAt == null) {
			createdAt = LocalDateTime.now();
		}

		if (status == null) {
			status = "SEARCHING";
		}
	}

	// ==============================
	// GETTERS
	// ==============================

	public Long getId() {
		return id;
	}

	public Long getPassengerId() {
		return passengerId;
	}

	public Double getPickupLatitude() {
		return pickupLatitude;
	}

	public Double getPickupLongitude() {
		return pickupLongitude;
	}

	public Double getDestinationLatitude() {
		return destinationLatitude;
	}

	public Double getDestinationLongitude() {
		return destinationLongitude;
	}

	public Double getDistanceKm() {
		return distanceKm;
	}

	public Double getEstimatedFare() {
		return estimatedFare;
	}

	public String getStatus() {
		return status;
	}

	public Long getAcceptedDriverId() {
		return acceptedDriverId;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	// ==============================
	// SETTERS
	// ==============================

	public void setId(Long id) {
		this.id = id;
	}

	public void setPassengerId(Long passengerId) {
		this.passengerId = passengerId;
	}

	public void setPickupLatitude(Double pickupLatitude) {
		this.pickupLatitude = pickupLatitude;
	}

	public void setPickupLongitude(Double pickupLongitude) {
		this.pickupLongitude = pickupLongitude;
	}

	public void setDestinationLatitude(Double destinationLatitude) {
		this.destinationLatitude = destinationLatitude;
	}

	public void setDestinationLongitude(Double destinationLongitude) {
		this.destinationLongitude = destinationLongitude;
	}

	public void setDistanceKm(Double distanceKm) {
		this.distanceKm = distanceKm;
	}

	public void setEstimatedFare(Double estimatedFare) {
		this.estimatedFare = estimatedFare;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public void setAcceptedDriverId(Long acceptedDriverId) {
		this.acceptedDriverId = acceptedDriverId;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public String getPassengerName() {
		return passengerName;
	}

	public void setPassengerName(String passengerName) {
		this.passengerName = passengerName;
	}

	public String getPassengerPhone() {
		return passengerPhone;
	}

	public void setPassengerPhone(String passengerPhone) {
		this.passengerPhone = passengerPhone;
	}

	public String getPickupAddress() {
		return pickupAddress;
	}

	public void setPickupAddress(String pickupAddress) {
		this.pickupAddress = pickupAddress;
	}

	public String getDropAddress() {
		return dropAddress;
	}

	public void setDropAddress(String dropAddress) {
		this.dropAddress = dropAddress;
	}

	public String getVehicleType() {
		return vehicleType;
	}

	public void setVehicleType(String vehicleType) {
		this.vehicleType = vehicleType;
	}

	public String getOtp() {
		return otp;
	}

	public void setOtp(String otp) {
		this.otp = otp;
	}

	public String getAcceptedDriverName() {
		return acceptedDriverName;
	}

	public void setAcceptedDriverName(String acceptedDriverName) {
		this.acceptedDriverName = acceptedDriverName;
	}

	public String getAcceptedDriverPhone() {
		return acceptedDriverPhone;
	}

	public void setAcceptedDriverPhone(String acceptedDriverPhone) {
		this.acceptedDriverPhone = acceptedDriverPhone;
	}

	public String getAcceptedVehicleInfo() {
		return acceptedVehicleInfo;
	}

	public void setAcceptedVehicleInfo(String acceptedVehicleInfo) {
		this.acceptedVehicleInfo = acceptedVehicleInfo;
	}

	public Long getPaymentTransactionId() {
		return paymentTransactionId;
	}

	public void setPaymentTransactionId(Long paymentTransactionId) {
		this.paymentTransactionId = paymentTransactionId;
	}

	public String getPaymentMethod() {
		return paymentMethod;
	}

	public void setPaymentMethod(String paymentMethod) {
		this.paymentMethod = paymentMethod;
	}

	public String getPaymentStatus() {
		return paymentStatus;
	}

	public void setPaymentStatus(String paymentStatus) {
		this.paymentStatus = paymentStatus;
	}
}