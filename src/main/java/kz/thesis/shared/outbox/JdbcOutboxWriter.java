package kz.thesis.shared.outbox;
import java.sql.Timestamp;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcOutboxWriter implements OutboxWriter {
    private final JdbcTemplate jdbc;
    public JdbcOutboxWriter(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public void append(OutboxMessage m) {
        jdbc.update("INSERT INTO thesis_outbox(id,routing_key,payload,created_at,available_at) VALUES (?,?,CAST(? AS jsonb),?,?)",
            m.messageId(),m.routingKey(),m.payloadJson(),Timestamp.from(m.createdAt()),Timestamp.from(m.createdAt()));
    }
}
