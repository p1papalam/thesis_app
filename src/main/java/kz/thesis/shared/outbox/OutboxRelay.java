package kz.thesis.shared.outbox;
/** Port for leased, retryable and confirmed delivery of saved outbox entries. */
public interface OutboxRelay { int publishPending(); }
