package kz.thesis.events.application.port;
import kz.thesis.events.application.*;
public interface IngestEventsUseCase { IngestionReceipt ingest(IngestEventsCommand command); }
