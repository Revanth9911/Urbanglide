package com.ridesharing.user.exception;

public class InvalidProfileDataException extends RuntimeException {
	public InvalidProfileDataException(String message) {
		super(message);
	}
}
