package com.example.library.exception;

/** Thrown when a file cannot be written to or read from disk. Mapped to HTTP 500. */
public class FileStorageException extends LocalizedException {

    public FileStorageException(String messageKey, Throwable cause, Object... arguments) {
        super(messageKey, cause, arguments);
    }
}
