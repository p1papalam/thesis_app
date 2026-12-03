package kz.thesis.shared.outbox;
import java.time.Clock;
import java.util.UUID;
import kz.thesis.configuration.PipelineProperties;
import kz.thesis.shared.messaging.MessagePublisher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
@Service
@ConditionalOnProperty(name="app.pipeline.enabled",havingValue="true")
public class DefaultOutboxRelay implements OutboxRelay {
    private final OutboxStore store; private final MessagePublisher publisher;
    private final PipelineProperties properties; private final Clock clock;
    public DefaultOutboxRelay(OutboxStore store,MessagePublisher publisher,PipelineProperties properties,Clock clock) {
        this.store=store;this.publisher=publisher;this.properties=properties;this.clock=clock;
    }
    public int publishPending() {
        UUID owner=UUID.randomUUID();int sent=0;
        for(var message:store.claim(owner,clock.instant(),properties.leaseDuration(),properties.relayBatchSize())) {
            try { publisher.publishConfirmed(message); store.complete(message.messageId(),owner,clock.instant());sent++; }
            catch(RuntimeException e) { store.fail(message.messageId(),owner,clock.instant().plus(properties.retryBackoff()),e.getClass().getSimpleName()); }
        }
        return sent;
    }
}
