package kz.thesis.shared.outbox;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(name="app.pipeline.enabled",havingValue="true")
public class OutboxSchedule {
    private final OutboxRelay relay;
    public OutboxSchedule(OutboxRelay relay) { this.relay=relay; }
    @Scheduled(fixedDelayString="${app.pipeline.relay-delay-ms}") public void tick() { relay.publishPending(); }
}
