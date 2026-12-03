package kz.thesis.events.api;
import java.nio.charset.StandardCharsets;
import java.time.temporal.ChronoUnit;
import kz.thesis.configuration.AppProperties;
import kz.thesis.events.application.IngestEventsCommand;
import kz.thesis.events.domain.SecurityEvent;
import kz.thesis.shared.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
@Component
public class EventRequestMapper {
    private final AppProperties properties;
    public EventRequestMapper(AppProperties properties) { this.properties=properties; }
    public IngestEventsCommand map(EventBatchRequest request) {
        var limits=properties.ingestion();
        if (request.events().size() > limits.maxBatchSize()) throw new ApiException(HttpStatus.BAD_REQUEST,"Batch exceeds limit");
        var collector=properties.security().collectorId(); // Development principal mapped by configured credentials.
        return new IngestEventsCommand(collector, request.events().stream().map(e -> {
            String payload=e.payload().toString();
            if (e.host().length()>limits.maxTextLength() || e.eventType().length()>limits.maxTextLength()
                || payload.getBytes(StandardCharsets.UTF_8).length>limits.maxPayloadBytes())
                throw new ApiException(HttpStatus.BAD_REQUEST,"Event exceeds configured limits");
            return new SecurityEvent(collector,e.eventId(),e.occurredAt().truncatedTo(ChronoUnit.MICROS),
                e.host(),e.sourceType(),e.eventType(),payload);
        }).toList());
    }
}
