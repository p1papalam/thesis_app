package kz.thesis.shared.messaging;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import kz.thesis.configuration.AppProperties;
import kz.thesis.shared.outbox.OutboxMessage;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
@Component
public class RabbitMessagePublisher implements MessagePublisher {
    private final RabbitTemplate rabbit;
    private final AppProperties properties;
    public RabbitMessagePublisher(RabbitTemplate rabbit, AppProperties properties) { this.rabbit=rabbit; this.properties=properties; }
    public void publishConfirmed(OutboxMessage value) {
        var data=new CorrelationData(value.messageId().toString());
        var message=MessageBuilder.withBody(value.payloadJson().getBytes(StandardCharsets.UTF_8))
            .setContentType(MessageProperties.CONTENT_TYPE_JSON).setDeliveryMode(MessageDeliveryMode.PERSISTENT)
            .setMessageId(value.messageId().toString()).build();
        rabbit.send(properties.messaging().exchange(),value.routingKey(),message,data);
        try {
            var confirm=data.getFuture().get(properties.messaging().confirmTimeout().toMillis(),TimeUnit.MILLISECONDS);
            if (!confirm.isAck() || data.getReturned()!=null) throw new IllegalStateException("Publication not confirmed/routed");
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException("Publisher interrupted",e);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("Confirmation failed",e);
        }
    }
}
