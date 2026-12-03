package kz.thesis.analysis.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.*;
import kz.thesis.analysis.application.port.*;
import kz.thesis.analysis.contract.AnalysisResult;
import kz.thesis.incidents.application.port.IncidentRepository;
import kz.thesis.incidents.domain.Incident;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class DefaultAnalysisResultHandler implements HandleAnalysisResultUseCase {
    private final AnalysisResultStore store;private final IncidentRepository incidents;
    private final ObjectMapper json;private final Clock clock;
    public DefaultAnalysisResultHandler(AnalysisResultStore store,IncidentRepository incidents,ObjectMapper json,Clock clock) {
        this.store=store;this.incidents=incidents;this.json=json;this.clock=clock;
    }
    @Transactional public void handle(AnalysisResult r) {
        if(r.messageId()==null || r.jobId()==null || r.modelVersion()==null || r.producer()==null || r.status()==null
            || r.completedAt()==null || r.findings()==null) throw new IllegalArgumentException("Incomplete result contract");
        var job=store.lockJob(r.jobId());
        if(!r.modelVersion().equals(job.modelVersion()) || !r.producer().name().equals(job.mode().name()))
            throw new IllegalArgumentException("Result version/provenance differs from job");
        var previous=store.existing(r.jobId());
        if(previous.isPresent()) {
            if(!json.valueToTree(previous.get()).equals(json.valueToTree(r))) throw new IllegalArgumentException("Conflicting result for completed job");
            return;
        }
        if(r.status()==AnalysisResult.Status.FAILED && !r.findings().isEmpty()) throw new IllegalArgumentException("Failed result cannot contain findings");
        if(r.status()==AnalysisResult.Status.FAILED && (r.errorCode()==null || r.errorCode().isBlank())) throw new IllegalArgumentException("Failed result requires errorCode");
        boolean mock=r.producer()==AnalysisResult.Producer.MOCK;
        store.save(r,clock.instant());
        var seen=new HashSet<UUID>();
        for(var f:r.findings()) {
            if(f==null || f.findingId()==null || !seen.add(f.findingId()) || f.title()==null || f.title().isBlank()
                || f.severity()==null || f.explanation()==null || f.eventIds()==null || f.eventIds().isEmpty())
                throw new IllegalArgumentException("Invalid finding");
            UUID alert=store.saveFinding(r.jobId(),f,mock);
            for(UUID event:new LinkedHashSet<>(f.eventIds())) store.attachEvidence(alert,job.batchId(),Objects.requireNonNull(event));
            UUID incident=UUID.randomUUID();
            // Initial demo policy: one finding -> one incident; no real correlation claims.
            incidents.create(new Incident(incident,f.title(),Incident.Status.OPEN,clock.instant(),0,mock));
            store.linkIncident(incident,alert);
        }
        store.finish(r.jobId(),r.status(),clock.instant());
        store.audit(r.jobId(),mock,clock.instant());
    }
}
