package com.ridesharing.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class CreatePaymentOrderRequest {

	@NotBlank(message = "Reference type is required (BOOKING or INSTANT_RIDE)")
	private String referenceType;

	private Long referenceId;

	@NotNull(message = "Passenger ID is required")
	@Positive(message = "Passenger ID must be positive")
	private Long passengerId;

	private String passengerName;

	private String passengerEmail;

	private Long driverId;

	@NotNull(message = "Amount is required")
	@Positive(message = "Amount must be greater than zero")
	private Double amount;

	private String paymentMethod; // UPI, CARD, WALLET, NETBANKING, RAZORPAY, CASH

	private String routeSummary;

	public String getReferenceType() {
		return referenceType;
	}

	public void setReferenceType(String referenceType) {
		this.referenceType = referenceType;
	}

	public Long getReferenceId() {
		return referenceId;
	}

	public void setReferenceId(Long referenceId) {
		this.referenceId = referenceId;
	}

	public Long getPassengerId() {
		return passengerId;
	}

	public void setPassengerId(Long passengerId) {
		this.passengerId = passengerId;
	}

	public String getPassengerName() {
		return passengerName;
	}

	public void setPassengerName(String passengerName) {
		this.passengerName = passengerName;
	}

	public String getPassengerEmail() {
		return passengerEmail;
	}

	public void setPassengerEmail(String passengerEmail) {
		this.passengerEmail = passengerEmail;
	}

	public Long getDriverId() {
		return driverId;
	}

	public void setDriverId(Long driverId) {
		this.driverId = driverId;
	}

	public Double getAmount() {
		return amount;
	}

	public void setAmount(Double amount) {
		this.amount = amount;
	}

	public String getPaymentMethod() {
		return paymentMethod;
	}

	public void setPaymentMethod(String paymentMethod) {
		this.paymentMethod = paymentMethod;
	}

	public String getRouteSummary() {
		return routeSummary;
	}

	public void setRouteSummary(String routeSummary) {
		this.routeSummary = routeSummary;
	}
}
