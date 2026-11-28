package com.ridesharing.ride.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "driver_locations")
public class DriverLocation {

	@Id
	private Long driverId;

	private Double latitude;

	private Double longitude;

	private Boolean online;

	private Boolean available;

	private LocalDateTime updatedAt;

	public DriverLocation() {
	}

	public Long getDriverId() {
		return driverId;
	}

	public Double getLatitude() {
		return latitude;
	}

	public Double getLongitude() {
		return longitude;
	}

	public Boolean getOnline() {
		return online;
	}

	public Boolean getAvailable() {
		return available;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}


	public void setDriverId(Long driverId) {
		this.driverId = driverId;
	}

	public void setLatitude(Double latitude) {
		this.latitude = latitude;
	}

	public void setLongitude(Double longitude) {
		this.longitude = longitude;
	}

	public void setOnline(Boolean online) {
		this.online = online;
	}

	public void setAvailable(Boolean available) {
		this.available = available;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}
}