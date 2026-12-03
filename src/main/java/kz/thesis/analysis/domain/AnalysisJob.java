package kz.thesis.analysis.domain;
import java.time.Instant;
import java.util.UUID;
public record AnalysisJob(UUID jobId, UUID batchId, String modelVersion, Instant createdAt) {}
