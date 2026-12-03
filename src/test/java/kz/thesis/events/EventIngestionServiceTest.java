package kz.thesis.events;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import com.fasterxml.jackson.databind.json.JsonMapper;
import kz.thesis.configuration.AppProperties;
import kz.thesis.events.application.*;
import kz.thesis.events.application.port.EventRepository;
import kz.thesis.events.domain.*;
import kz.thesis.analysis.application.port.AnalysisJobRepository;
import kz.thesis.shared.outbox.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
class EventIngestionServiceTest {
    private final EventRepository events=mock(EventRepository.class);
    private final AnalysisJobRepository jobs=mock(AnalysisJobRepository.class);
    private final OutboxWriter outbox=mock(OutboxWriter.class);
    private final UUID collector=UUID.randomUUID();
    private final SecurityEvent event=new SecurityEvent(collector,UUID.randomUUID(),Instant.EPOCH,"host",SourceType.LINUX,"login","{}");
    private EventIngestionService service() {
        var properties=new AppProperties(null,new AppProperties.Ingestion(2,1024,512,255,"model-v1"),
            new AppProperties.Messaging("jobs","results","dead","","classic",Duration.ofSeconds(5)),null);
        return new EventIngestionService(events,jobs,outbox,properties,JsonMapper.builder().addModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).build(),Clock.fixed(Instant.EPOCH,ZoneOffset.UTC),UUID::randomUUID);
    }
    @Test void duplicateOnlyBatchDoesNotCreateAnotherJobOrOutbox() {
        when(events.insertIfNew(any(),any(),any())).thenReturn(false);
        var receipt=service().ingest(new IngestEventsCommand(collector,List.of(event)));
        assertThat(receipt.accepted()).isZero();
        assertThat(receipt.jobId()).isNull();
        verifyNoInteractions(jobs,outbox);
    }
    @Test void newEventsCreateJobAndOutboxWithoutDirectBrokerAccess() {
        when(events.insertIfNew(any(),any(),any())).thenReturn(true);
        var receipt=service().ingest(new IngestEventsCommand(collector,List.of(event)));
        assertThat(receipt.accepted()).isEqualTo(1);
        verify(jobs).create(argThat(j->j.jobId().equals(receipt.jobId())));
        verify(outbox).append(argThat(m->m.routingKey().equals("jobs") && m.payloadJson().contains(receipt.jobId().toString())));
    }
    @Test void limitRejectedBeforeDatabaseMutation() {
        assertThatThrownBy(()->service().ingest(new IngestEventsCommand(collector,List.of(event,event,event))))
            .isInstanceOf(kz.thesis.shared.api.ApiException.class);
        verifyNoInteractions(events,jobs,outbox);
    }
}
