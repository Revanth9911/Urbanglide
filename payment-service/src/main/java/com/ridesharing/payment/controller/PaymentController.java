package com.ridesharing.payment.controller;

import com.ridesharing.payment.dto.CreatePaymentOrderRequest;
import com.ridesharing.payment.dto.GatewayConfigResponse;
import com.ridesharing.payment.dto.PaymentOrderResponse;
import com.ridesharing.payment.dto.VerifyPaymentRequest;
import com.ridesharing.payment.entity.PaymentTransaction;
import com.ridesharing.payment.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@Validated
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@GetMapping("/test")
	public String test() {
		return "Payment Service Working!";
	}

	@GetMapping("/config")
	public GatewayConfigResponse getConfig() {
		return paymentService.getGatewayConfig();
	}

	@PostMapping("/orders")
	public PaymentOrderResponse createOrder(@Valid @RequestBody CreatePaymentOrderRequest request) {
		return paymentService.createOrder(request);
	}

	@PostMapping("/verify")
	public PaymentTransaction verifyPayment(@Valid @RequestBody VerifyPaymentRequest request) {
		return paymentService.verifyPayment(request);
	}

	@PostMapping("/sandbox/complete/{id}")
	public PaymentTransaction completeSandbox(
			@PathVariable @Positive(message = "Transaction ID must be positive") Long id,
			@RequestParam(defaultValue = "UPI") String paymentMethod) {
		return paymentService.completeSandboxPayment(id, paymentMethod);
	}

	@PutMapping("/{id}/link")
	public PaymentTransaction linkReference(
			@PathVariable @Positive(message = "Transaction ID must be positive") Long id,
			@RequestParam String referenceType,
			@RequestParam @Positive(message = "Reference ID must be positive") Long referenceId) {
		return paymentService.linkReference(id, referenceType, referenceId);
	}

	@PostMapping("/{id}/refund")
	public PaymentTransaction refundTransaction(
			@PathVariable @Positive(message = "Transaction ID must be positive") Long id,
			@RequestParam(required = false) String reason) {
		return paymentService.refundTransaction(id, reason);
	}

	@PostMapping("/reference/{referenceType}/{referenceId}/refund")
	public PaymentTransaction refundByReference(
			@PathVariable String referenceType,
			@PathVariable @Positive(message = "Reference ID must be positive") Long referenceId,
			@RequestParam(required = false) String reason) {
		return paymentService.refundByReference(referenceType, referenceId, reason);
	}

	@GetMapping("/{id}")
	public PaymentTransaction getById(
			@PathVariable @Positive(message = "Transaction ID must be positive") Long id) {
		return paymentService.getById(id);
	}

	@GetMapping("/my")
	public List<PaymentTransaction> getMyPayments(Authentication authentication) {
		return paymentService.getMyPaymentsByEmail(authentication.getName());
	}

	@GetMapping("/passenger/{passengerId}")
	public List<PaymentTransaction> getPassengerPayments(
			@PathVariable @Positive(message = "Passenger ID must be positive") Long passengerId) {
		return paymentService.getPassengerPayments(passengerId);
	}

	@GetMapping("/driver/{driverId}")
	public List<PaymentTransaction> getDriverPayments(
			@PathVariable @Positive(message = "Driver ID must be positive") Long driverId) {
		return paymentService.getDriverPayments(driverId);
	}
}
