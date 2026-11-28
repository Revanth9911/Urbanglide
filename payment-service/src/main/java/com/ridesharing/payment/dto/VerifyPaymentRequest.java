package com.ridesharing.payment.dto;

import jakarta.validation.constraints.NotBlank;

public class VerifyPaymentRequest {

	@NotBlank(message = "Razorpay Order ID is required")
	private String razorpayOrderId;

	@NotBlank(message = "Razorpay Payment ID is required")
	private String razorpayPaymentId;

	@NotBlank(message = "Razorpay Signature is required")
	private String razorpaySignature;

	private String paymentMethod;

	public String getRazorpayOrderId() {
		return razorpayOrderId;
	}

	public void setRazorpayOrderId(String razorpayOrderId) {
		this.razorpayOrderId = razorpayOrderId;
	}

	public String getRazorpayPaymentId() {
		return razorpayPaymentId;
	}

	public void setRazorpayPaymentId(String razorpayPaymentId) {
		this.razorpayPaymentId = razorpayPaymentId;
	}

	public String getRazorpaySignature() {
		return razorpaySignature;
	}

	public void setRazorpaySignature(String razorpaySignature) {
		this.razorpaySignature = razorpaySignature;
	}

	public String getPaymentMethod() {
		return paymentMethod;
	}

	public void setPaymentMethod(String paymentMethod) {
		this.paymentMethod = paymentMethod;
	}
}
