package kz.thesis.shared.messaging;
import kz.thesis.shared.outbox.OutboxMessage;
public interface MessagePublisher { void publishConfirmed(OutboxMessage message); }
