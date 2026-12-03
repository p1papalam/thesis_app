package kz.thesis.events.domain;
import java.time.Instant;
import java.util.UUID;
public record SecurityEvent(UUID collectorId, UUID eventId, Instant occurredAt,
        String host, SourceType sourceType, String eventType, String payloadJson) {}
