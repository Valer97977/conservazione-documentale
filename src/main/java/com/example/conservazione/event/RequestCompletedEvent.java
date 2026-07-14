package com.example.conservazione.event;

import java.time.Instant;

/**
 * Domain event published when a conservation request reaches {@code COMPLETED}
 * (PLUS requirement: "evento di completamento richiesta").
 *
 * <p>Published in-process via Spring's {@code ApplicationEventPublisher}. In a distributed
 * setup this is the natural seam to forward onto Kafka/RabbitMQ (see README).</p>
 */
public record RequestCompletedEvent(
        Long requestId,
        String producerId,
        String externalId,
        Instant completedAt
) {
}
