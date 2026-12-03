package kz.thesis.analysis;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.*;
import java.util.*;
import kz.thesis.analysis.application.DefaultAnalysisResultHandler;
import kz.thesis.analysis.application.port.AnalysisResultStore;
import kz.thesis.analysis.contract.AnalysisResult;
import kz.thesis.configuration.AnalysisProperties.Mode;
import kz.thesis.incidents.application.port.IncidentRepository;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class ResultHandlerTest {
    private final AnalysisResultStore store=mock(AnalysisResultStore.class);
    private final IncidentRepository incidents=mock(IncidentRepository.class);
    private final DefaultAnalysisResultHandler handler=new DefaultAnalysisResultHandler(store,incidents,
        JsonMapper.builder().addModule(new JavaTimeModule()).build(),Clock.systemUTC());
    private AnalysisResult result() {
        return new AnalysisResult(UUID.randomUUID(),UUID.randomUUID(),"demo",AnalysisResult.Producer.MOCK,
            AnalysisResult.Status.COMPLETED,Instant.EPOCH,List.of(),null);
    }
    @Test void redeliveryDoesNotPersistAgain() {
        var r=result();when(store.lockJob(r.jobId())).thenReturn(new AnalysisResultStore.JobLock(UUID.randomUUID(),"demo",Mode.MOCK));
        when(store.existing(r.jobId())).thenReturn(Optional.of(r));handler.handle(r);
        verify(store,never()).save(any(),any());verifyNoInteractions(incidents);
    }
    @Test void mismatchedProvenanceIsRejected() {
        var r=result();when(store.lockJob(r.jobId())).thenReturn(new AnalysisResultStore.JobLock(UUID.randomUUID(),"demo",Mode.EXTERNAL));
        assertThatThrownBy(()->handler.handle(r)).isInstanceOf(IllegalArgumentException.class);
        verify(store,never()).save(any(),any());
    }
}
