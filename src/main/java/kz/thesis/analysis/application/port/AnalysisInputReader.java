package kz.thesis.analysis.application.port;
import java.util.*;
import kz.thesis.configuration.AnalysisProperties.Mode;
public interface AnalysisInputReader {
    Input load(UUID jobId);
    record Input(UUID jobId, UUID batchId, String modelVersion, Mode mode, java.time.Instant createdAt, List<Event> events) {}
    record Event(UUID eventId, Map<String,Object> payload) {}
}
