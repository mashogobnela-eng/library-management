package com.example.library.exception;

/** Thrown when request parameters are invalid (e.g. unknown sort field). Mapped to HTTP 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
