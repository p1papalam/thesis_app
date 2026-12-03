package kz.thesis.shared.outbox;
import java.time.Instant;
import java.util.UUID;
public record OutboxMessage(UUID messageId, String routingKey, String payloadJson, Instant createdAt) {}
