package com.example.conservazione.exception;

/**
 * Thrown when a request with the same {@code (producerId, externalId)} already exists.
 * Maps to HTTP 409 Conflict.
 */
public class DuplicateRequestException extends RuntimeException {

    public DuplicateRequestException(String producerId, String externalId) {
        super("A conservation request already exists for producerId=%s and externalId=%s"
                .formatted(producerId, externalId));
    }
}
