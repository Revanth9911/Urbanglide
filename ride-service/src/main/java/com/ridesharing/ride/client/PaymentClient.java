package com.ridesharing.ride.client;

import com.ridesharing.ride.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient(name = "PAYMENT-SERVICE", configuration = FeignClientConfig.class)
public interface PaymentClient {

	@PutMapping("/api/payments/{id}/link")
	Map<String, Object> linkReference(@PathVariable("id") Long transactionId,
			@RequestParam("referenceType") String referenceType,
			@RequestParam("referenceId") Long referenceId);

	@PostMapping("/api/payments/{id}/refund")
	Map<String, Object> refundTransaction(@PathVariable("id") Long transactionId,
			@RequestParam(value = "reason", required = false) String reason);
}
