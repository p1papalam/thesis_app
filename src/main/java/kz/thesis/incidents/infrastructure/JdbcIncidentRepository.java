package kz.thesis.incidents.infrastructure;
import java.sql.Timestamp;
import java.util.*;
import kz.thesis.incidents.application.port.IncidentRepository;
import kz.thesis.incidents.domain.Incident;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcIncidentRepository implements IncidentRepository {
    private final JdbcTemplate jdbc;
    public JdbcIncidentRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public Optional<Incident> find(UUID id) {
        return jdbc.query("SELECT id,title,status,created_at,version,is_mock FROM thesis_incidents WHERE id=?",
            (rs,n)->new Incident(rs.getObject("id",UUID.class),rs.getString("title"),Incident.Status.valueOf(rs.getString("status")),
                rs.getTimestamp("created_at").toInstant(),rs.getLong("version"),rs.getBoolean("is_mock")),id).stream().findFirst();
    }
    public java.util.List<Incident> list(int limit,int offset) {
        return jdbc.query("SELECT id,title,status,created_at,version,is_mock FROM thesis_incidents ORDER BY created_at DESC,id LIMIT ? OFFSET ?",
            (rs,n)->new Incident(rs.getObject("id",UUID.class),rs.getString("title"),Incident.Status.valueOf(rs.getString("status")),
                rs.getTimestamp("created_at").toInstant(),rs.getLong("version"),rs.getBoolean("is_mock")),limit,offset);
    }
    public void create(Incident i) {
        jdbc.update("INSERT INTO thesis_incidents(id,title,status,created_at,version,is_mock) VALUES (?,?,?,?,?,?)",
            i.id(),i.title(),i.status().name(),Timestamp.from(i.createdAt()),i.version(),i.isMock());
    }
    public boolean updateStatus(UUID id, Incident.Status status, long expectedVersion) {
        return jdbc.update("UPDATE thesis_incidents SET status=?,version=version+1 WHERE id=? AND version=?",
            status.name(),id,expectedVersion)==1;
    }
}
