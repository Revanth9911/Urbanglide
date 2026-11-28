package com.ridesharing.payment.dto;

import com.ridesharing.payment.entity.PaymentTransaction;

public class PaymentOrderResponse {

	private PaymentTransaction transaction;
	private String razorpayKeyId;
	private String gatewayMode;
	private boolean razorpayCheckoutEnabled;
	private long amountInPaise;
	private String currency;

	public PaymentOrderResponse() {
	}

	public PaymentOrderResponse(PaymentTransaction transaction, String razorpayKeyId, String gatewayMode,
			boolean razorpayCheckoutEnabled, long amountInPaise, String currency) {
		this.transaction = transaction;
		this.razorpayKeyId = razorpayKeyId;
		this.gatewayMode = gatewayMode;
		this.razorpayCheckoutEnabled = razorpayCheckoutEnabled;
		this.amountInPaise = amountInPaise;
		this.currency = currency;
	}

	public PaymentTransaction getTransaction() {
		return transaction;
	}

	public String getRazorpayKeyId() {
		return razorpayKeyId;
	}

	public String getGatewayMode() {
		return gatewayMode;
	}

	public boolean isRazorpayCheckoutEnabled() {
		return razorpayCheckoutEnabled;
	}

	public long getAmountInPaise() {
		return amountInPaise;
	}

	public String getCurrency() {
		return currency;
	}
}
