package kz.thesis.analysis.application.port;
import java.util.Optional;
import java.util.UUID;
import kz.thesis.analysis.domain.AnalysisJob;
public interface AnalysisJobRepository {
    void create(AnalysisJob job);
    Optional<JobView> find(UUID jobId);
    record JobView(UUID jobId, UUID batchId, String status, String modelVersion) {}
}
