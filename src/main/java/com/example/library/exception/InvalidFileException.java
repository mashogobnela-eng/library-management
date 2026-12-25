package com.example.library.exception;

/** Thrown when an uploaded file is empty or is not an allowed image type. Mapped to HTTP 400. */
public class InvalidFileException extends BadRequestException {

    public InvalidFileException(String messageKey, Object... arguments) {
        super(messageKey, arguments);
    }
}
