package kz.thesis.events.application;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;
import kz.thesis.analysis.application.port.AnalysisJobRepository;
import kz.thesis.analysis.domain.AnalysisJob;
import kz.thesis.configuration.AppProperties;
import kz.thesis.events.application.port.*;
import kz.thesis.shared.outbox.*;
import org.springframework.http.HttpStatus;
import kz.thesis.shared.api.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class EventIngestionService implements IngestEventsUseCase {
    private final EventRepository events;
    private final AnalysisJobRepository jobs;
    private final OutboxWriter outbox;
    private final AppProperties properties;
    private final ObjectMapper json;
    private final Clock clock;
    private final Supplier<UUID> ids;
    public EventIngestionService(EventRepository events, AnalysisJobRepository jobs, OutboxWriter outbox,
            AppProperties properties, ObjectMapper json, Clock clock, Supplier<UUID> ids) {
        this.events=events; this.jobs=jobs; this.outbox=outbox; this.properties=properties;
        this.json=json; this.clock=clock; this.ids=ids;
    }
    @Override @Transactional
    public IngestionReceipt ingest(IngestEventsCommand command) {
        if (command.events().isEmpty() || command.events().size() > properties.ingestion().maxBatchSize())
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid batch size");
        var now = clock.instant();
        UUID batchId = ids.get();
        events.createBatch(batchId, command.collectorId(), now);
        int accepted = 0;
        for (var event : command.events()) {
            if (!event.collectorId().equals(command.collectorId())) throw new IllegalArgumentException("Collector mismatch");
            if (events.insertIfNew(batchId, event, now)) accepted++;
        }
        UUID jobId = null;
        if (accepted > 0) {
            jobId = ids.get();
            var job = new AnalysisJob(jobId, batchId, properties.ingestion().modelVersion(), now);
            jobs.create(job);
            try {
                outbox.append(new OutboxMessage(ids.get(), properties.messaging().jobsQueue(), json.writeValueAsString(job), now));
            } catch (JsonProcessingException e) { throw new IllegalStateException("Cannot encode job", e); }
        }
        return new IngestionReceipt(batchId, jobId, accepted, command.events().size()-accepted);
    }
}
