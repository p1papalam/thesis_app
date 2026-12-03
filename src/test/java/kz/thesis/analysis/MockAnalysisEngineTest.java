package kz.thesis.analysis;
import java.time.Instant;
import java.util.*;
import kz.thesis.analysis.application.port.AnalysisInputReader;
import kz.thesis.analysis.contract.AnalysisResult.*;
import kz.thesis.analysis.infrastructure.mock.MockAnalysisEngine;
import kz.thesis.configuration.AnalysisProperties;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class MockAnalysisEngineTest {
    private final MockAnalysisEngine engine=new MockAnalysisEngine(new AnalysisProperties(AnalysisProperties.Mode.MOCK,
        new AnalysisProperties.Mock("mockScenario","alert","error","MOCK_FAILURE","[MOCK] Test","Demo only",Severity.HIGH)));
    private AnalysisInputReader.Input input(String scenario) {
        return new AnalysisInputReader.Input(UUID.randomUUID(),UUID.randomUUID(),"demo-v1",AnalysisProperties.Mode.MOCK,Instant.EPOCH,
            List.of(new AnalysisInputReader.Event(UUID.randomUUID(),Map.of("mockScenario",scenario))));
    }
    @Test void normalCompletesWithoutFindings() {
        var result=engine.analyze(input("normal"));
        assertThat(result.status()).isEqualTo(Status.COMPLETED);assertThat(result.findings()).isEmpty();assertThat(result.producer()).isEqualTo(Producer.MOCK);
    }
    @Test void alertIsMarkedAndRetryIsDeterministic() {
        var input=input("alert");var result=engine.analyze(input);
        assertThat(result).isEqualTo(engine.analyze(input));
        assertThat(result.findings()).hasSize(1);assertThat(result.findings().getFirst().explanation()).containsEntry("isMock",true);
    }
    @Test void requestedFailureIsAnExplicitResult() {
        var result=engine.analyze(input("error"));
        assertThat(result.status()).isEqualTo(Status.FAILED);assertThat(result.errorCode()).isEqualTo("MOCK_FAILURE");assertThat(result.findings()).isEmpty();
    }
    @Test void refusesExternalJob() {
        var input=input("alert");
        assertThatThrownBy(()->engine.analyze(new AnalysisInputReader.Input(input.jobId(),input.batchId(),input.modelVersion(),
            AnalysisProperties.Mode.EXTERNAL,input.createdAt(),input.events()))).isInstanceOf(IllegalArgumentException.class);
    }
}
