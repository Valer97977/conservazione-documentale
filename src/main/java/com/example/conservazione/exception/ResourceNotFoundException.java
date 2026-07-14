package com.example.conservazione.exception;

/**
 * Thrown when a requested aggregate does not exist. Maps to HTTP 404.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException conservationRequest(Long id) {
        return new ResourceNotFoundException("Conservation request not found: id=" + id);
    }
}
