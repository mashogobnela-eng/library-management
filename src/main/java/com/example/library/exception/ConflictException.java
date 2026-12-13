package com.example.library.exception;

/** Thrown when a request conflicts with existing data (duplicate ISBN, email, name...). Mapped to HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
