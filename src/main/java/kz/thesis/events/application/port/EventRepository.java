package kz.thesis.events.application.port;
import java.time.Instant;
import java.util.UUID;
import kz.thesis.events.domain.SecurityEvent;
public interface EventRepository {
    void createBatch(UUID batchId, UUID collectorId, Instant receivedAt);
    /** False for identical duplicate. Conflicting reuse of identity throws. */
    boolean insertIfNew(UUID batchId, SecurityEvent event, Instant receivedAt);
}
