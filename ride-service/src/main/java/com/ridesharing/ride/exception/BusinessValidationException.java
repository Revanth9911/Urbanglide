package com.ridesharing.ride.exception;

public class BusinessValidationException extends RuntimeException {
	public BusinessValidationException(String message) {
		super(message);
	}
}
