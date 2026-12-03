package kz.thesis.analysis.contract;
import java.time.Instant;
import java.util.*;
public record AnalysisResult(UUID messageId, UUID jobId, String modelVersion, Producer producer, Status status,
        Instant completedAt, List<Finding> findings, String errorCode) {
    public enum Producer { MOCK, EXTERNAL }
    public enum Status { COMPLETED, FAILED }
    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
    public record Finding(UUID findingId, List<UUID> eventIds, Severity severity, String title, Map<String,Object> explanation) {}
}
