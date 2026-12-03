package kz.thesis.shared.outbox;
import java.time.*;
import java.util.*;
public interface OutboxStore {
    List<OutboxMessage> claim(UUID owner, Instant now, Duration lease, int limit);
    void complete(UUID id, UUID owner, Instant now);
    void fail(UUID id, UUID owner, Instant retryAt, String errorType);
}
