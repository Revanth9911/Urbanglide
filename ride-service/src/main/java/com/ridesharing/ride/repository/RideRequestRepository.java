package com.ridesharing.ride.repository;

import com.ridesharing.ride.entity.RideRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RideRequestRepository extends JpaRepository<RideRequest, Long> {

	List<RideRequest> findByStatus(String status);

	List<RideRequest> findByPassengerIdOrderByCreatedAtDesc(Long passengerId);

	List<RideRequest> findByAcceptedDriverIdOrderByCreatedAtDesc(Long acceptedDriverId);
}