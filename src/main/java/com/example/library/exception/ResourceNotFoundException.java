package com.example.library.exception;

/** Thrown when a requested entity or file does not exist. Mapped to HTTP 404. */
public class ResourceNotFoundException extends LocalizedException {

    public ResourceNotFoundException(String messageKey, Object... arguments) {
        super(messageKey, null, arguments);
    }
}
