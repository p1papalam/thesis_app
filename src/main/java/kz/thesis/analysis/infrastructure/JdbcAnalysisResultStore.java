package kz.thesis.analysis.infrastructure;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import kz.thesis.analysis.application.port.AnalysisResultStore;
import kz.thesis.analysis.contract.AnalysisResult;
import kz.thesis.configuration.AnalysisProperties.Mode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcAnalysisResultStore implements AnalysisResultStore {
    private final JdbcTemplate jdbc; private final ObjectMapper json;
    public JdbcAnalysisResultStore(JdbcTemplate jdbc,ObjectMapper json) { this.jdbc=jdbc;this.json=json; }
    public JobLock lockJob(UUID job) {
        return jdbc.queryForObject("SELECT batch_id,model_version,execution_mode FROM thesis_analysis_jobs WHERE id=? FOR UPDATE",
            (rs,n)->new JobLock(rs.getObject("batch_id",UUID.class),rs.getString("model_version"),Mode.valueOf(rs.getString("execution_mode"))),job);
    }
    public Optional<AnalysisResult> existing(UUID job) {
        return jdbc.query("SELECT payload::text AS payload FROM thesis_analysis_results WHERE job_id=?",(rs,n)-> {
            try { return json.readValue(rs.getString("payload"),AnalysisResult.class); }
            catch(java.io.IOException e) { throw new IllegalStateException("Cannot decode stored result",e); }
        },job).stream().findFirst();
    }
    public void save(AnalysisResult r,Instant now) {
        jdbc.update("INSERT INTO thesis_inbox(message_id,received_at,job_id) VALUES (?,?,?)",r.messageId(),Timestamp.from(now),r.jobId());
        jdbc.update("INSERT INTO thesis_analysis_results(job_id,message_id,payload,producer) VALUES (?,?,CAST(? AS jsonb),?)",
            r.jobId(),r.messageId(),encode(r),r.producer().name());
    }
    public UUID saveFinding(UUID job,AnalysisResult.Finding finding,boolean mock) {
        UUID alert=UUID.randomUUID();
        jdbc.update("INSERT INTO thesis_alerts(id,job_id,finding_id,severity,title,explanation,is_mock) VALUES (?,?,?,?,?,CAST(? AS jsonb),?)",
            alert,job,finding.findingId(),finding.severity().name(),finding.title(),encode(finding.explanation()),mock);
        return alert;
    }
    public void attachEvidence(UUID alert,UUID batch,UUID event) {
        int count=jdbc.update("INSERT INTO thesis_alert_events(alert_id,event_id) SELECT ?,id FROM thesis_events WHERE batch_id=? AND event_id=? ON CONFLICT DO NOTHING",alert,batch,event);
        if(count!=1) throw new IllegalArgumentException("Evidence does not belong to job or is duplicated");
    }
    public void linkIncident(UUID incident,UUID alert) {
        jdbc.update("INSERT INTO thesis_incident_alerts(incident_id,alert_id) VALUES (?,?)",incident,alert);
    }
    public void finish(UUID job,AnalysisResult.Status status,Instant now) {
        jdbc.update("UPDATE thesis_analysis_jobs SET status=?,completed_at=? WHERE id=?",status.name(),Timestamp.from(now),job);
    }
    public void audit(UUID job,boolean mock,Instant now) {
        jdbc.update("INSERT INTO thesis_audit_events(actor,action,entity_id,details,created_at) VALUES (?,?,?,CAST(? AS jsonb),?)",
            "analysis-worker","analysis.result.saved",job,encode(Map.of("isMock",mock)),Timestamp.from(now));
    }
    private String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch(com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException("Cannot encode result",e); }
    }
}
