package com.ridesharing.payment.repository;

import com.ridesharing.payment.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

	List<PaymentTransaction> findByPassengerIdOrderByCreatedAtDesc(Long passengerId);

	List<PaymentTransaction> findByDriverIdOrderByCreatedAtDesc(Long driverId);

	List<PaymentTransaction> findByPassengerEmailOrderByCreatedAtDesc(String passengerEmail);

	Optional<PaymentTransaction> findByRazorpayOrderId(String razorpayOrderId);

	Optional<PaymentTransaction> findFirstByReferenceTypeAndReferenceIdOrderByCreatedAtDesc(String referenceType,
			Long referenceId);
}
