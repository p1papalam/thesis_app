package kz.thesis.events.api;
import jakarta.validation.Valid;
import kz.thesis.events.application.IngestionReceipt;
import kz.thesis.events.application.port.IngestEventsUseCase;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("${app.api.events-path}")
public class EventController {
    private final IngestEventsUseCase ingest;
    private final EventRequestMapper mapper;
    public EventController(IngestEventsUseCase ingest, EventRequestMapper mapper) { this.ingest=ingest; this.mapper=mapper; }
    @PostMapping public ResponseEntity<IngestionReceipt> accept(@Valid @RequestBody EventBatchRequest request) {
        return ResponseEntity.accepted().body(ingest.ingest(mapper.map(request)));
    }
}
