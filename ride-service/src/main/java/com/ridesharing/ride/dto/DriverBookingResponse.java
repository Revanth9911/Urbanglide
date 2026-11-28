package com.ridesharing.ride.dto;

public class DriverBookingResponse {

	private Long id;
	private Long rideId;
	private Long passengerId;
	private String passengerName;
	private String passengerPhone;
	private String passengerGender;
	private String passengerProfileImage;
	private Double passengerRating;
	private String pickupLocation;
	private String dropLocation;
	private String rideDate;
	private String rideTime;
	private Integer seatsBooked;
	private Double totalPrice;
	private String status;
	private String paymentMethod;
	private String paymentStatus;

	public DriverBookingResponse() {
	}

	public DriverBookingResponse(Long id, Long rideId, Long passengerId, String passengerName, Integer seatsBooked,
			Double totalPrice, String status) {
		this(id, rideId, passengerId, passengerName, null, null, null, null, null, null, null, null, seatsBooked,
				totalPrice, status);
	}

	public DriverBookingResponse(Long id, Long rideId, Long passengerId, String passengerName, String passengerPhone,
			String passengerGender, String passengerProfileImage, Double passengerRating, String pickupLocation,
			String dropLocation, String rideDate, String rideTime, Integer seatsBooked, Double totalPrice,
			String status) {
		this.id = id;
		this.rideId = rideId;
		this.passengerId = passengerId;
		this.passengerName = passengerName;
		this.passengerPhone = passengerPhone;
		this.passengerGender = passengerGender;
		this.passengerProfileImage = passengerProfileImage;
		this.passengerRating = passengerRating;
		this.pickupLocation = pickupLocation;
		this.dropLocation = dropLocation;
		this.rideDate = rideDate;
		this.rideTime = rideTime;
		this.seatsBooked = seatsBooked;
		this.totalPrice = totalPrice;
		this.status = status;
	}

	public Long getId() {
		return id;
	}

	public Long getRideId() {
		return rideId;
	}

	public Long getPassengerId() {
		return passengerId;
	}

	public String getPassengerName() {
		return passengerName;
	}

	public Integer getSeatsBooked() {
		return seatsBooked;
	}

	public Double getTotalPrice() {
		return totalPrice;
	}

	public String getStatus() {
		return status;
	}

	public String getPassengerPhone() {
		return passengerPhone;
	}

	public String getPassengerGender() {
		return passengerGender;
	}

	public String getPassengerProfileImage() {
		return passengerProfileImage;
	}

	public Double getPassengerRating() {
		return passengerRating;
	}

	public String getPickupLocation() {
		return pickupLocation;
	}

	public String getDropLocation() {
		return dropLocation;
	}

	public String getRideDate() {
		return rideDate;
	}

	public String getRideTime() {
		return rideTime;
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