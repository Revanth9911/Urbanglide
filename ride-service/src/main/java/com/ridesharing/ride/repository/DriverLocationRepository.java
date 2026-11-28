package com.ridesharing.ride.repository;

import com.ridesharing.ride.entity.DriverLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DriverLocationRepository extends JpaRepository<DriverLocation, Long> {

	List<DriverLocation> findByOnlineTrueAndAvailableTrue();
}