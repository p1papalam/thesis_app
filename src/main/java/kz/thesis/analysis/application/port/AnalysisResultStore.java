package kz.thesis.analysis.application.port;
import java.time.Instant;
import java.util.*;
import kz.thesis.analysis.contract.AnalysisResult;
import kz.thesis.configuration.AnalysisProperties.Mode;
public interface AnalysisResultStore {
    JobLock lockJob(UUID jobId);
    Optional<AnalysisResult> existing(UUID jobId);
    void save(AnalysisResult result,Instant receivedAt);
    UUID saveFinding(UUID jobId,AnalysisResult.Finding finding,boolean mock);
    void attachEvidence(UUID alertId,UUID batchId,UUID eventId);
    void linkIncident(UUID incidentId,UUID alertId);
    void finish(UUID jobId,AnalysisResult.Status status,Instant receivedAt);
    void audit(UUID jobId,boolean mock,Instant receivedAt);
    record JobLock(UUID batchId,String modelVersion,Mode mode) {}
}
