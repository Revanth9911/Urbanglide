package com.ridesharing.payment.dto;

public class GatewayConfigResponse {

	private String keyId;
	private String gatewayMode;
	private String currency;
	private boolean razorpayCheckoutEnabled;

	public GatewayConfigResponse(String keyId, String gatewayMode, String currency, boolean razorpayCheckoutEnabled) {
		this.keyId = keyId;
		this.gatewayMode = gatewayMode;
		this.currency = currency;
		this.razorpayCheckoutEnabled = razorpayCheckoutEnabled;
	}

	public String getKeyId() {
		return keyId;
	}

	public String getGatewayMode() {
		return gatewayMode;
	}

	public String getCurrency() {
		return currency;
	}

	public boolean isRazorpayCheckoutEnabled() {
		return razorpayCheckoutEnabled;
	}
}
