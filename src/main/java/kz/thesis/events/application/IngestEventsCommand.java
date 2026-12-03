package kz.thesis.events.application;
import java.util.List;
import java.util.UUID;
import kz.thesis.events.domain.SecurityEvent;
public record IngestEventsCommand(UUID collectorId, List<SecurityEvent> events) {}
