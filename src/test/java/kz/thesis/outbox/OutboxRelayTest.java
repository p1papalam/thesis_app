package kz.thesis.outbox;
import java.time.*;
import java.util.*;
import kz.thesis.configuration.PipelineProperties;
import kz.thesis.shared.messaging.MessagePublisher;
import kz.thesis.shared.outbox.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class OutboxRelayTest {
    private final OutboxStore store=mock(OutboxStore.class);
    private final MessagePublisher publisher=mock(MessagePublisher.class);
    private final OutboxMessage message=new OutboxMessage(UUID.randomUUID(),"jobs","{}",Instant.EPOCH);
    private DefaultOutboxRelay relay() {
        var p=new PipelineProperties(true,1000,10,Duration.ofSeconds(60),Duration.ofSeconds(5),3,250,5,1);
        when(store.claim(any(),any(),any(),anyInt())).thenReturn(List.of(message));
        return new DefaultOutboxRelay(store,publisher,p,Clock.fixed(Instant.EPOCH,ZoneOffset.UTC));
    }
    @Test void completesOnlyAfterPublisherConfirmation() {
        assertThat(relay().publishPending()).isEqualTo(1);
        var order=inOrder(publisher,store);order.verify(publisher).publishConfirmed(message);
        order.verify(store).complete(eq(message.messageId()),any(),eq(Instant.EPOCH));
    }
    @Test void failedPublishRetainsMessageForRetry() {
        doThrow(new IllegalStateException()).when(publisher).publishConfirmed(message);
        assertThat(relay().publishPending()).isZero();
        verify(store,never()).complete(any(),any(),any());
        verify(store).fail(eq(message.messageId()),any(),eq(Instant.EPOCH.plusSeconds(5)),eq("IllegalStateException"));
    }
}
