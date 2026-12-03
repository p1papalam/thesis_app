package kz.thesis.analysis.infrastructure;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.thesis.analysis.application.port.HandleAnalysisResultUseCase;
import kz.thesis.analysis.contract.AnalysisResult;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(name="app.pipeline.enabled",havingValue="true")
public class AnalysisResultListener {
    private final HandleAnalysisResultUseCase handler;private final ObjectMapper json;
    public AnalysisResultListener(HandleAnalysisResultUseCase handler,ObjectMapper json) {this.handler=handler;this.json=json;}
    @RabbitListener(queues="${app.messaging.results-queue}",containerFactory="pipelineListenerFactory")
    public void receive(Message message) throws java.io.IOException {
        handler.handle(json.readValue(message.getBody(),AnalysisResult.class));
        // Transactional handler commits before returning; AUTO ack follows successful listener completion.
    }
}
