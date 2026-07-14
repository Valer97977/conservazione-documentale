package com.example.conservazione.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Demo consumer of {@link RequestCompletedEvent}.
 *
 * <p>Bound to {@code AFTER_COMMIT} so downstream side effects only run once the completion is
 * durably persisted — never on a transaction that later rolls back.</p>
 */
@Slf4j
@Component
public class RequestCompletedEventListener {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRequestCompleted(RequestCompletedEvent event) {
        // Placeholder for real side effects (notify producer, push to a broker, update read model, ...).
        log.info("Conservation request completed: id={}, producerId={}, externalId={}, at={}",
                event.requestId(), event.producerId(), event.externalId(), event.completedAt());
    }
}
