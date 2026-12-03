package kz.thesis.shared.messaging;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.*;
import kz.thesis.configuration.AppProperties;
import kz.thesis.shared.outbox.OutboxMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.stereotype.Component;
@Component
public class ConfirmedParkingRecoverer implements MessageRecoverer {
    private final MessagePublisher publisher;private final AppProperties properties;private final ObjectMapper json;private final Clock clock;
    public ConfirmedParkingRecoverer(MessagePublisher publisher,AppProperties properties,ObjectMapper json,Clock clock) {
        this.publisher=publisher;this.properties=properties;this.json=json;this.clock=clock;
    }
    public void recover(Message message,Throwable error) {
        try {
            var envelope=Map.of("bodyBase64",Base64.getEncoder().encodeToString(message.getBody()),
                "sourceQueue",Objects.toString(message.getMessageProperties().getConsumerQueue(),"unknown"),
                "errorType",error.getClass().getSimpleName(),"parkedAt",clock.instant().toString());
            publisher.publishConfirmed(new OutboxMessage(UUID.randomUUID(),properties.messaging().deadQueue(),json.writeValueAsString(envelope),clock.instant()));
        } catch(com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException("Cannot park message",e); }
        // Exceptions from publisher propagate: original delivery must NOT be acknowledged.
    }
}
