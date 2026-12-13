package com.example.library.exception;

/** Thrown when a file cannot be written to or read from disk. Mapped to HTTP 500. */
public class FileStorageException extends RuntimeException {

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
