package kz.thesis.analysis.infrastructure.mock;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import kz.thesis.analysis.application.port.*;
import kz.thesis.analysis.domain.AnalysisJob;
import kz.thesis.configuration.AppProperties;
import kz.thesis.shared.messaging.MessagePublisher;
import kz.thesis.shared.outbox.OutboxMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(name={"app.pipeline.enabled"},havingValue="true")
public class MockJobListener {
    private final org.springframework.beans.factory.ObjectProvider<AnalysisEngine> engines;
    private final AnalysisInputReader input;private final MessagePublisher publisher;
    private final ObjectMapper json;private final AppProperties properties;private final Clock clock;
    public MockJobListener(org.springframework.beans.factory.ObjectProvider<AnalysisEngine> engines,AnalysisInputReader input,
            MessagePublisher publisher,ObjectMapper json,AppProperties properties,Clock clock) {
        this.engines=engines;this.input=input;this.publisher=publisher;this.json=json;this.properties=properties;this.clock=clock;
    }
    @RabbitListener(queues="${app.messaging.jobs-queue}",containerFactory="pipelineListenerFactory",
        autoStartup="#{'${app.analysis.mode}'.equalsIgnoreCase('mock')}")
    public void receive(Message message) throws java.io.IOException {
        var job=json.readValue(message.getBody(),AnalysisJob.class);
        var snapshot=input.load(job.jobId());
        if(!snapshot.batchId().equals(job.batchId()) || !snapshot.modelVersion().equals(job.modelVersion()))
            throw new IllegalArgumentException("Job payload differs from database");
        var result=engines.getObject().analyze(snapshot);
        publisher.publishConfirmed(new OutboxMessage(result.messageId(),properties.messaging().resultsQueue(),json.writeValueAsString(result),clock.instant()));
    }
}
