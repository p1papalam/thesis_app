package kz.thesis.analysis.infrastructure;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import kz.thesis.analysis.application.port.AnalysisInputReader;
import kz.thesis.configuration.AnalysisProperties.Mode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcAnalysisInputReader implements AnalysisInputReader {
    private final JdbcTemplate jdbc; private final ObjectMapper json;
    public JdbcAnalysisInputReader(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc=jdbc; this.json=json; }
    public Input load(UUID id) {
        var job=jdbc.queryForMap("SELECT batch_id,model_version,execution_mode,created_at FROM thesis_analysis_jobs WHERE id=?",id);
        UUID batch=(UUID)job.get("batch_id");
        var events=jdbc.query("SELECT event_id,payload::text AS payload FROM thesis_events WHERE batch_id=? ORDER BY id",
            (rs,n)-> {
                try { return new Event(rs.getObject("event_id",UUID.class),json.readValue(rs.getString("payload"),new TypeReference<Map<String,Object>>(){})); }
                catch (java.io.IOException e) { throw new IllegalStateException("Invalid event payload",e); }
            },batch);
        return new Input(id,batch,(String)job.get("model_version"),Mode.valueOf((String)job.get("execution_mode")),((java.sql.Timestamp)job.get("created_at")).toInstant(),events);
    }
}
