package com.ridesharing.payment.exception;

public class BusinessConflictException extends RuntimeException {
	public BusinessConflictException(String message) {
		super(message);
	}
}
