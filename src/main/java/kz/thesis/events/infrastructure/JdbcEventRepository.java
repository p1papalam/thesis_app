package kz.thesis.events.infrastructure;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import kz.thesis.events.application.port.EventRepository;
import kz.thesis.events.domain.SecurityEvent;
import kz.thesis.shared.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcEventRepository implements EventRepository {
    private final JdbcTemplate jdbc;
    public JdbcEventRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    @Override public void createBatch(UUID batchId, UUID collectorId, Instant receivedAt) {
        jdbc.update("INSERT INTO thesis_event_batches(id,collector_id,received_at) VALUES (?,?,?)",batchId,collectorId,Timestamp.from(receivedAt));
    }
    @Override public boolean insertIfNew(UUID batchId, SecurityEvent e, Instant receivedAt) {
        int count=jdbc.update("""
            INSERT INTO thesis_events(collector_id,event_id,batch_id,occurred_at,received_at,host,source_type,event_type,payload)
            VALUES (?,?,?,?,?,?,?,?,CAST(? AS jsonb)) ON CONFLICT (collector_id,event_id) DO NOTHING
            """,e.collectorId(),e.eventId(),batchId,Timestamp.from(e.occurredAt()),Timestamp.from(receivedAt),
            e.host(),e.sourceType().name(),e.eventType(),e.payloadJson());
        if (count>0) return true;
        Boolean identical=jdbc.queryForObject("""
            SELECT occurred_at=? AND host=? AND source_type=? AND event_type=? AND payload=CAST(? AS jsonb)
            FROM thesis_events WHERE collector_id=? AND event_id=?
            """,Boolean.class,Timestamp.from(e.occurredAt()),e.host(),e.sourceType().name(),e.eventType(),
            e.payloadJson(),e.collectorId(),e.eventId());
        if (!Boolean.TRUE.equals(identical)) throw new ApiException(HttpStatus.CONFLICT,"Event identity reused with different content");
        return false;
    }
}
