package com.ridesharing.ride.service;

import com.ridesharing.ride.dto.BookingRequest;
import com.ridesharing.ride.dto.DriverBookingResponse;
import com.ridesharing.ride.entity.Booking;

import java.util.List;

public interface BookingService {

    Booking createBooking(BookingRequest request);

    Booking getBookingById(Long id);

    List<Booking> getBookingsByPassenger(Long passengerId);

    List<Booking> getBookingsByCurrentPassenger();

    List<Booking> getBookingsByRide(Long rideId);

    List<DriverBookingResponse> getBookingsByDriver();

    Booking acceptBooking(Long id);

    Booking acceptBooking(Long id, String otp);

    Booking rejectBooking(Long id);

    Booking cancelBooking(Long id);
}