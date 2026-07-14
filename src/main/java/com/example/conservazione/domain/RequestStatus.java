package com.example.conservazione.domain;

import java.util.Set;

/**
 * Lifecycle states of a conservation request.
 *
 * <p>The state machine is intentionally encoded on the enum itself so that the single
 * source of truth for "which transition is legal" lives in the domain, not scattered
 * across the service layer.</p>
 *
 * <pre>
 *   RECEIVED ──validate──► VALIDATED ──complete──► COMPLETED
 *        │
 *        └──validate(fail)──► REJECTED
 * </pre>
 */
public enum RequestStatus {

    /** Request accepted and persisted, not yet validated. */
    RECEIVED,

    /** Request passed validation and is eligible for completion. */
    VALIDATED,

    /** Request failed validation; terminal state. */
    REJECTED,

    /** Preservation completed; terminal state. */
    COMPLETED;

    /**
     * @return {@code true} if a direct transition from this state to {@code target} is allowed.
     */
    public boolean canTransitionTo(RequestStatus target) {
        return allowedTransitions().contains(target);
    }

    private Set<RequestStatus> allowedTransitions() {
        return switch (this) {
            case RECEIVED -> Set.of(VALIDATED, REJECTED);
            case VALIDATED -> Set.of(COMPLETED);
            case REJECTED, COMPLETED -> Set.of(); // terminal states
        };
    }

    public boolean isTerminal() {
        return allowedTransitions().isEmpty();
    }
}
