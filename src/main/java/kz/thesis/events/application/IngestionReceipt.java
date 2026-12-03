package kz.thesis.events.application;
import java.util.UUID;
public record IngestionReceipt(UUID batchId, UUID jobId, int accepted, int duplicates) {}
