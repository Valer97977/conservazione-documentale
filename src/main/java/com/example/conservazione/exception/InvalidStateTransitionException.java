package com.example.conservazione.exception;

import com.example.conservazione.domain.RequestStatus;

/**
 * Thrown when an operation is attempted from a state that does not allow it
 * (e.g. completing a request that was never validated). Maps to HTTP 409 Conflict.
 */
public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(RequestStatus from, RequestStatus to) {
        super("Illegal state transition: %s -> %s".formatted(from, to));
    }
}
