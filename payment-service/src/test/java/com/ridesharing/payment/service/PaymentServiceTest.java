package com.ridesharing.payment.service;

import com.ridesharing.payment.dto.CreatePaymentOrderRequest;
import com.ridesharing.payment.dto.PaymentOrderResponse;
import com.ridesharing.payment.dto.VerifyPaymentRequest;
import com.ridesharing.payment.entity.PaymentTransaction;
import com.ridesharing.payment.exception.BusinessValidationException;
import com.ridesharing.payment.repository.PaymentTransactionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

	@Mock
	private PaymentTransactionRepository repository;

	private final RazorpayGatewayClient sandboxClient = new RazorpayGatewayClient("", "", "testSandboxSecret2026");

	@Test
	@DisplayName("Should create Razorpay order, verify HMAC-SHA256 signature, reject tampered signature, and refund")
	void createVerifyAndRefundLifecycle() {
		PaymentService service = new PaymentService(repository, sandboxClient);

		CreatePaymentOrderRequest req = new CreatePaymentOrderRequest();
		req.setReferenceType("BOOKING");
		req.setReferenceId(15L);
		req.setPassengerId(20L);
		req.setPassengerName("Sneha Nair");
		req.setPassengerEmail("sneha@urbanglide.test");
		req.setDriverId(5L);
		req.setAmount(450.5);
		req.setPaymentMethod("UPI");
		req.setRouteSummary("Hitech City -> Airport");

		when(repository.save(any(PaymentTransaction.class))).thenAnswer(inv -> {
			PaymentTransaction tx = inv.getArgument(0);
			if (tx.getId() == null) {
				tx.setId(100L);
			}
			return tx;
		});

		PaymentOrderResponse order = service.createOrder(req);

		assertThat(order.getGatewayMode()).isEqualTo("SANDBOX");
		assertThat(order.getAmountInPaise()).isEqualTo(45050L);
		assertThat(order.getTransaction().getStatus()).isEqualTo("CREATED");
		assertThat(order.getTransaction().getRazorpayOrderId()).startsWith("order_sbx_");

		PaymentTransaction stored = order.getTransaction();
		when(repository.findByRazorpayOrderId(stored.getRazorpayOrderId())).thenReturn(Optional.of(stored));

		VerifyPaymentRequest badVerify = new VerifyPaymentRequest();
		badVerify.setRazorpayOrderId(stored.getRazorpayOrderId());
		badVerify.setRazorpayPaymentId("pay_123");
		badVerify.setRazorpaySignature("tampered_signature");

		assertThatThrownBy(() -> service.verifyPayment(badVerify))
				.isInstanceOf(BusinessValidationException.class)
				.hasMessageContaining("Invalid Razorpay payment signature");

		String validSig = sandboxClient.computeSignature(stored.getRazorpayOrderId(), "pay_123");
		VerifyPaymentRequest goodVerify = new VerifyPaymentRequest();
		goodVerify.setRazorpayOrderId(stored.getRazorpayOrderId());
		goodVerify.setRazorpayPaymentId("pay_123");
		goodVerify.setRazorpaySignature(validSig);

		PaymentTransaction paid = service.verifyPayment(goodVerify);
		assertThat(paid.getStatus()).isEqualTo("PAID");
		assertThat(paid.getPaidAt()).isNotNull();

		when(repository.findFirstByReferenceTypeAndReferenceIdOrderByCreatedAtDesc("BOOKING", 15L))
				.thenReturn(Optional.of(paid));

		PaymentTransaction refunded = service.refundByReference("BOOKING", 15L, "Passenger cancelled");
		assertThat(refunded.getStatus()).isEqualTo("REFUNDED");
		assertThat(refunded.getRefundId()).startsWith("rfnd_sbx_");
		assertThat(refunded.getRefundReason()).isEqualTo("Passenger cancelled");
	}

	@Test
	@DisplayName("Should mark CASH orders directly as CASH_ON_RIDE")
	void cashOrderSkipsRazorpayOrder() {
		PaymentService service = new PaymentService(repository, sandboxClient);
		CreatePaymentOrderRequest req = new CreatePaymentOrderRequest();
		req.setReferenceType("INSTANT_RIDE");
		req.setPassengerId(21L);
		req.setAmount(120.0);
		req.setPaymentMethod("CASH");

		when(repository.save(any(PaymentTransaction.class))).thenAnswer(inv -> {
			PaymentTransaction tx = inv.getArgument(0);
			tx.setId(200L);
			return tx;
		});

		PaymentOrderResponse order = service.createOrder(req);
		assertThat(order.getGatewayMode()).isEqualTo("CASH");
		assertThat(order.getTransaction().getStatus()).isEqualTo("CASH_ON_RIDE");
		assertThat(order.getTransaction().getRazorpayOrderId()).isNull();
	}
}
