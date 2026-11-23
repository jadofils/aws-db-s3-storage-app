package com.onward.photos.exception;

/** The upload or request is invalid. Answered with 400 and the message shown to the user. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
