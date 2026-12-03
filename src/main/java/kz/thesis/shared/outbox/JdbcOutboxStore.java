package kz.thesis.shared.outbox;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcOutboxStore implements OutboxStore {
    private final JdbcTemplate jdbc;
    public JdbcOutboxStore(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public List<OutboxMessage> claim(UUID owner,Instant now,Duration lease,int limit) {
        return jdbc.query("""
            WITH picked AS (
              SELECT id FROM thesis_outbox WHERE published_at IS NULL AND available_at<=?
                AND (lease_until IS NULL OR lease_until<?) ORDER BY created_at,id
              FOR UPDATE SKIP LOCKED LIMIT ?
            ) UPDATE thesis_outbox o SET lease_owner=?,lease_until=?,attempts=o.attempts+1
              FROM picked WHERE o.id=picked.id RETURNING o.id,o.routing_key,o.payload::text,o.created_at
            """,(rs,n)->new OutboxMessage(rs.getObject("id",UUID.class),rs.getString("routing_key"),
                rs.getString("payload"),rs.getTimestamp("created_at").toInstant()),Timestamp.from(now),Timestamp.from(now),
                limit,owner,Timestamp.from(now.plus(lease)));
    }
    public void complete(UUID id,UUID owner,Instant now) {
        jdbc.update("UPDATE thesis_outbox SET published_at=?,lease_owner=NULL,lease_until=NULL,last_error=NULL WHERE id=? AND lease_owner=?",
            Timestamp.from(now),id,owner);
    }
    public void fail(UUID id,UUID owner,Instant retryAt,String errorType) {
        jdbc.update("UPDATE thesis_outbox SET available_at=?,last_error=?,lease_owner=NULL,lease_until=NULL WHERE id=? AND lease_owner=?",
            Timestamp.from(retryAt),errorType,id,owner);
    }
}
