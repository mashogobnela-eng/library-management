package com.example.library.exception;

/** Thrown when request parameters are invalid (e.g. unknown sort field). Mapped to HTTP 400. */
public class BadRequestException extends LocalizedException {

    public BadRequestException(String messageKey, Object... arguments) {
        super(messageKey, null, arguments);
    }
}
