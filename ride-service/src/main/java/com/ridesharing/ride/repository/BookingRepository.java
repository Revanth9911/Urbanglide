package com.ridesharing.ride.repository;

import com.ridesharing.ride.entity.Booking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingRepository
        extends JpaRepository<Booking, Long> {

    List<Booking> findByPassengerId(Long passengerId);

    List<Booking> findByRideId(Long rideId);

    List<Booking> findByRideIdIn(
            List<Long> rideIds
    );

    boolean existsByRideIdAndPassengerIdAndStatus(
            Long rideId,
            Long passengerId,
            String status
    );
}