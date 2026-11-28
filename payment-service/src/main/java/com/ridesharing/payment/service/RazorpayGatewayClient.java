package com.ridesharing.payment.service;

import com.ridesharing.payment.exception.BusinessValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * Integrates with Razorpay REST API v1 (Orders & Refunds) when Razorpay Test API keys
 * are configured, and executes identical HMAC-SHA256 signature verification in Sandbox mode
 * when no external API keys are set yet.
 */
@Component
public class RazorpayGatewayClient {

	private static final String RAZORPAY_API_BASE = "https://api.razorpay.com/v1";

	private final String keyId;
	private final String keySecret;
	private final String sandboxSecret;
	private final RestClient restClient;

	public RazorpayGatewayClient(
			@Value("${razorpay.key.id:}") String keyId,
			@Value("${razorpay.key.secret:}") String keySecret,
			@Value("${razorpay.sandbox.secret:urbanGlideRazorpaySandboxSecret2026}") String sandboxSecret) {
		this.keyId = keyId != null ? keyId.trim() : "";
		this.keySecret = keySecret != null ? keySecret.trim() : "";
		this.sandboxSecret = sandboxSecret;
		this.restClient = RestClient.builder().baseUrl(RAZORPAY_API_BASE).build();
	}

	public boolean isLiveRazorpayConfigured() {
		return !keyId.isEmpty() && !keySecret.isEmpty();
	}

	public String getPublicKeyId() {
		return isLiveRazorpayConfigured() ? keyId : "rzp_test_sandbox_urbanglide";
	}

	public String getGatewayMode() {
		return isLiveRazorpayConfigured() ? "RAZORPAY_TEST" : "SANDBOX";
	}

	@SuppressWarnings("unchecked")
	public String createOrder(long amountInPaise, String currency, String receipt) {
		if (!isLiveRazorpayConfigured()) {
			return "order_sbx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
		}

		try {
			Map<String, Object> payload = Map.of(
					"amount", amountInPaise,
					"currency", currency,
					"receipt", receipt);
			Map<String, Object> response = restClient.post()
					.uri("/orders")
					.header("Authorization", basicAuthHeader())
					.contentType(MediaType.APPLICATION_JSON)
					.body(payload)
					.retrieve()
					.body(Map.class);
			Object orderId = response != null ? response.get("id") : null;
			if (orderId == null || orderId.toString().isBlank()) {
				throw new BusinessValidationException("Razorpay did not return an order ID");
			}
			return orderId.toString();
		} catch (BusinessValidationException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new BusinessValidationException("Razorpay order creation failed: " + ex.getMessage());
		}
	}

	@SuppressWarnings("unchecked")
	public String refundPayment(String razorpayPaymentId, long amountInPaise, String reason) {
		if (!isLiveRazorpayConfigured()) {
			return "rfnd_sbx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
		}

		try {
			Map<String, Object> payload = Map.of(
					"amount", amountInPaise,
					"notes", Map.of("reason", reason != null ? reason : "Ride cancelled or rejected"));
			Map<String, Object> response = restClient.post()
					.uri("/payments/{id}/refund", razorpayPaymentId)
					.header("Authorization", basicAuthHeader())
					.contentType(MediaType.APPLICATION_JSON)
					.body(payload)
					.retrieve()
					.body(Map.class);
			Object refundId = response != null ? response.get("id") : null;
			return refundId != null ? refundId.toString() : "rfnd_live_" + System.currentTimeMillis();
		} catch (Exception ex) {
			throw new BusinessValidationException("Razorpay refund failed: " + ex.getMessage());
		}
	}

	public boolean verifySignature(String orderId, String paymentId, String signature) {
		if (orderId == null || paymentId == null || signature == null) {
			return false;
		}
		String expected = computeSignature(orderId, paymentId);
		return MessageDigest.isEqual(
				expected.getBytes(StandardCharsets.UTF_8),
				signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
	}

	public String computeSignature(String orderId, String paymentId) {
		String activeSecret = isLiveRazorpayConfigured() ? keySecret : sandboxSecret;
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			SecretKeySpec secretKeySpec = new SecretKeySpec(activeSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
			mac.init(secretKeySpec);
			String data = orderId + "|" + paymentId;
			byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder(hash.length * 2);
			for (byte b : hash) {
				String h = Integer.toHexString(0xff & b);
				if (h.length() == 1) {
					hex.append('0');
				}
				hex.append(h);
			}
			return hex.toString();
		} catch (Exception ex) {
			throw new IllegalStateException("HMAC-SHA256 verification unavailable", ex);
		}
	}

	private String basicAuthHeader() {
		String token = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
		return "Basic " + token;
	}
}
