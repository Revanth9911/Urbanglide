package com.ridesharing.payment.service;

import com.ridesharing.payment.dto.CreatePaymentOrderRequest;
import com.ridesharing.payment.dto.GatewayConfigResponse;
import com.ridesharing.payment.dto.PaymentOrderResponse;
import com.ridesharing.payment.dto.VerifyPaymentRequest;
import com.ridesharing.payment.entity.PaymentTransaction;
import com.ridesharing.payment.exception.BusinessConflictException;
import com.ridesharing.payment.exception.BusinessValidationException;
import com.ridesharing.payment.exception.ResourceNotFoundException;
import com.ridesharing.payment.repository.PaymentTransactionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

	private final PaymentTransactionRepository repository;
	private final RazorpayGatewayClient razorpayClient;

	public PaymentService(PaymentTransactionRepository repository, RazorpayGatewayClient razorpayClient) {
		this.repository = repository;
		this.razorpayClient = razorpayClient;
	}

	public GatewayConfigResponse getGatewayConfig() {
		return new GatewayConfigResponse(
				razorpayClient.getPublicKeyId(),
				razorpayClient.getGatewayMode(),
				"INR",
				razorpayClient.isLiveRazorpayConfigured());
	}

	@Transactional
	public PaymentOrderResponse createOrder(CreatePaymentOrderRequest request) {
		String refType = normalizeReferenceType(request.getReferenceType());
		String method = request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()
				? request.getPaymentMethod().trim().toUpperCase()
				: "RAZORPAY";
		double roundedAmount = Math.round(request.getAmount() * 100.0) / 100.0;
		long amountInPaise = Math.round(roundedAmount * 100.0);

		String email = request.getPassengerEmail();
		if (email == null || email.isBlank()) {
			Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			if (auth != null && auth.getPrincipal() instanceof String principalEmail) {
				email = principalEmail;
			}
		}

		PaymentTransaction tx = new PaymentTransaction();
		tx.setReferenceType(refType);
		tx.setReferenceId(request.getReferenceId());
		tx.setPassengerId(request.getPassengerId());
		tx.setPassengerName(request.getPassengerName());
		tx.setPassengerEmail(email);
		tx.setDriverId(request.getDriverId());
		tx.setAmount(roundedAmount);
		tx.setCurrency("INR");
		tx.setPaymentMethod(method);
		tx.setRouteSummary(request.getRouteSummary());
		tx.setReceiptNumber("UG-" + System.currentTimeMillis());
		tx.setCreatedAt(LocalDateTime.now());

		if ("CASH".equals(method)) {
			tx.setGatewayMode("CASH");
			tx.setStatus("CASH_ON_RIDE");
			PaymentTransaction saved = repository.save(tx);
			return new PaymentOrderResponse(
					saved,
					razorpayClient.getPublicKeyId(),
					"CASH",
					false,
					amountInPaise,
					"INR");
		}

		String orderId = razorpayClient.createOrder(amountInPaise, "INR", tx.getReceiptNumber());
		tx.setGatewayMode(razorpayClient.getGatewayMode());
		tx.setStatus("CREATED");
		tx.setRazorpayOrderId(orderId);
		PaymentTransaction saved = repository.save(tx);

		return new PaymentOrderResponse(
				saved,
				razorpayClient.getPublicKeyId(),
				razorpayClient.getGatewayMode(),
				razorpayClient.isLiveRazorpayConfigured(),
				amountInPaise,
				"INR");
	}

	@Transactional
	public PaymentTransaction verifyPayment(VerifyPaymentRequest request) {
		PaymentTransaction tx = repository.findByRazorpayOrderId(request.getRazorpayOrderId().trim())
				.orElseThrow(() -> new ResourceNotFoundException("Payment order not found"));

		if ("PAID".equalsIgnoreCase(tx.getStatus())) {
			return tx;
		}
		if ("REFUNDED".equalsIgnoreCase(tx.getStatus()) || "CANCELLED".equalsIgnoreCase(tx.getStatus())) {
			throw new BusinessConflictException("Closed payment order cannot be verified");
		}

		boolean valid = razorpayClient.verifySignature(
				tx.getRazorpayOrderId(),
				request.getRazorpayPaymentId().trim(),
				request.getRazorpaySignature().trim());
		if (!valid) {
			throw new BusinessValidationException("Invalid Razorpay payment signature");
		}

		tx.setRazorpayPaymentId(request.getRazorpayPaymentId().trim());
		tx.setRazorpaySignature(request.getRazorpaySignature().trim());
		if (request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()) {
			tx.setPaymentMethod(request.getPaymentMethod().trim().toUpperCase());
		}
		tx.setStatus("PAID");
		tx.setPaidAt(LocalDateTime.now());
		return repository.save(tx);
	}

	/**
	 * Executes sandbox checkout completion ONLY when live Razorpay keys are not configured.
	 */
	@Transactional
	public PaymentTransaction completeSandboxPayment(Long transactionId, String paymentMethod) {
		if (razorpayClient.isLiveRazorpayConfigured()) {
			throw new BusinessConflictException(
					"Sandbox completion is disabled when live Razorpay test keys are active");
		}
		PaymentTransaction tx = repository.findById(transactionId)
				.orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found"));
		if (tx.getRazorpayOrderId() == null) {
			throw new BusinessValidationException("Cash transactions do not use Razorpay order checkout");
		}

		String syntheticPaymentId = "pay_sbx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
		String signature = razorpayClient.computeSignature(tx.getRazorpayOrderId(), syntheticPaymentId);

		VerifyPaymentRequest verifyReq = new VerifyPaymentRequest();
		verifyReq.setRazorpayOrderId(tx.getRazorpayOrderId());
		verifyReq.setRazorpayPaymentId(syntheticPaymentId);
		verifyReq.setRazorpaySignature(signature);
		verifyReq.setPaymentMethod(paymentMethod);
		return verifyPayment(verifyReq);
	}

	@Transactional
	public PaymentTransaction linkReference(Long transactionId, String referenceType, Long referenceId) {
		if (referenceId == null || referenceId <= 0) {
			throw new BusinessValidationException("Reference ID must be positive");
		}
		PaymentTransaction tx = repository.findById(transactionId)
				.orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found"));
		tx.setReferenceType(normalizeReferenceType(referenceType));
		tx.setReferenceId(referenceId);
		return repository.save(tx);
	}

	@Transactional
	public PaymentTransaction refundTransaction(Long transactionId, String reason) {
		PaymentTransaction tx = repository.findById(transactionId)
				.orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found"));
		return applyRefund(tx, reason);
	}

	@Transactional
	public PaymentTransaction refundByReference(String referenceType, Long referenceId, String reason) {
		PaymentTransaction tx = repository
				.findFirstByReferenceTypeAndReferenceIdOrderByCreatedAtDesc(
						normalizeReferenceType(referenceType), referenceId)
				.orElseThrow(() -> new ResourceNotFoundException("No payment found for reference"));
		return applyRefund(tx, reason);
	}

	private PaymentTransaction applyRefund(PaymentTransaction tx, String reason) {
		if ("REFUNDED".equalsIgnoreCase(tx.getStatus()) || "CANCELLED".equalsIgnoreCase(tx.getStatus())) {
			return tx;
		}
		String resolvedReason = reason != null && !reason.isBlank() ? reason : "Booking cancelled or rejected";

		if ("PAID".equalsIgnoreCase(tx.getStatus())) {
			long paise = Math.round(tx.getAmount() * 100.0);
			String refundId = razorpayClient.refundPayment(tx.getRazorpayPaymentId(), paise, resolvedReason);
			tx.setRefundId(refundId);
			tx.setRefundReason(resolvedReason);
			tx.setStatus("REFUNDED");
			tx.setRefundedAt(LocalDateTime.now());
			return repository.save(tx);
		}

		tx.setRefundReason(resolvedReason);
		tx.setStatus("CANCELLED");
		tx.setRefundedAt(LocalDateTime.now());
		return repository.save(tx);
	}

	public List<PaymentTransaction> getPassengerPayments(Long passengerId) {
		return repository.findByPassengerIdOrderByCreatedAtDesc(passengerId);
	}

	public List<PaymentTransaction> getDriverPayments(Long driverId) {
		return repository.findByDriverIdOrderByCreatedAtDesc(driverId);
	}

	public List<PaymentTransaction> getMyPaymentsByEmail(String email) {
		return repository.findByPassengerEmailOrderByCreatedAtDesc(email);
	}

	public PaymentTransaction getById(Long id) {
		return repository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found"));
	}

	private String normalizeReferenceType(String referenceType) {
		String normalized = referenceType != null ? referenceType.trim().toUpperCase() : "";
		if (!"BOOKING".equals(normalized) && !"INSTANT_RIDE".equals(normalized)) {
			throw new BusinessValidationException("Reference type must be BOOKING or INSTANT_RIDE");
		}
		return normalized;
	}
}
