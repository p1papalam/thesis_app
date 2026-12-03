package kz.thesis.analysis.infrastructure;
import java.sql.Timestamp;
import java.util.*;
import kz.thesis.configuration.AnalysisProperties;
import kz.thesis.analysis.application.port.AnalysisJobRepository;
import kz.thesis.analysis.domain.AnalysisJob;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class JdbcAnalysisJobRepository implements AnalysisJobRepository {
    private final JdbcTemplate jdbc;
    private final AnalysisProperties analysis;
    public JdbcAnalysisJobRepository(JdbcTemplate jdbc, AnalysisProperties analysis) { this.jdbc=jdbc; this.analysis=analysis; }
    public void create(AnalysisJob j) {
        jdbc.update("INSERT INTO thesis_analysis_jobs(id,batch_id,model_version,status,created_at,execution_mode) VALUES (?,?,?,'QUEUED',?,?)",
            j.jobId(),j.batchId(),j.modelVersion(),Timestamp.from(j.createdAt()),analysis.mode().name());
    }
    public Optional<JobView> find(UUID id) {
        return jdbc.query("SELECT id,batch_id,status,model_version FROM thesis_analysis_jobs WHERE id=?",
            (rs,n)->new JobView(rs.getObject("id",UUID.class),rs.getObject("batch_id",UUID.class),rs.getString("status"),rs.getString("model_version")),id).stream().findFirst();
    }
}
