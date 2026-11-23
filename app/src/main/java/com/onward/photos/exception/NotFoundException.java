package com.onward.photos.exception;

/** The photo does not exist (or is deleted). Answered with 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
