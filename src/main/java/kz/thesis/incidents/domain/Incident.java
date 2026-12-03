package kz.thesis.incidents.domain;
import java.time.Instant;
import java.util.UUID;
public record Incident(UUID id, String title, Status status, Instant createdAt, long version, boolean isMock) {
    public enum Status { OPEN, INVESTIGATING, RESOLVED, FALSE_POSITIVE }
}
