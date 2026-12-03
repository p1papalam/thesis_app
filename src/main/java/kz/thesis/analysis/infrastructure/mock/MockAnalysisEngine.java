package kz.thesis.analysis.infrastructure.mock;
import java.nio.charset.StandardCharsets;
import java.util.*;
import kz.thesis.analysis.application.port.*;
import kz.thesis.analysis.contract.AnalysisResult;
import kz.thesis.analysis.contract.AnalysisResult.*;
import kz.thesis.configuration.AnalysisProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(name="app.analysis.mode",havingValue="mock")
public class MockAnalysisEngine implements AnalysisEngine {
    private final AnalysisProperties properties;
    public MockAnalysisEngine(AnalysisProperties properties) { this.properties=properties; }
    public AnalysisResult analyze(AnalysisInputReader.Input input) {
        if (input.mode()!=AnalysisProperties.Mode.MOCK) throw new IllegalArgumentException("Mock cannot process external job");
        var p=properties.mock();
        UUID resultId=stableId(input.jobId(),"result");
        boolean error=input.events().stream().anyMatch(e->p.errorValue().equals(e.payload().get(p.scenarioField())));
        var evidence=input.events().stream().filter(e->p.alertValue().equals(e.payload().get(p.scenarioField())))
            .map(AnalysisInputReader.Event::eventId).distinct().toList();
        var findings=error || evidence.isEmpty()? List.<Finding>of(): List.of(new Finding(stableId(input.jobId(),"finding"),
            evidence,p.severity(),p.title(),Map.of("isMock",true,"description",p.explanation())));
        // Stable timestamp makes retried jobs produce the same logical result.
        return new AnalysisResult(resultId,input.jobId(),input.modelVersion(),Producer.MOCK,
            error?Status.FAILED:Status.COMPLETED, input.createdAt(),findings,error?p.errorCode():null);
    }
    private UUID stableId(UUID job, String purpose) {
        return UUID.nameUUIDFromBytes((job+":"+purpose).getBytes(StandardCharsets.UTF_8));
    }
}
