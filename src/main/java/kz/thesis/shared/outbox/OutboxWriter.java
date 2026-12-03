package kz.thesis.shared.outbox;
public interface OutboxWriter { void append(OutboxMessage message); }
