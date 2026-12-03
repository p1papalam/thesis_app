package kz.thesis.configuration;
import kz.thesis.shared.messaging.ConfirmedParkingRecoverer;
import org.springframework.amqp.rabbit.config.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;
@Configuration @EnableScheduling
@ConditionalOnProperty(name="app.pipeline.enabled",havingValue="true")
public class PipelineConfiguration {
    @Bean public SimpleRabbitListenerContainerFactory pipelineListenerFactory(ConnectionFactory connection,PipelineProperties p,ConfirmedParkingRecoverer recoverer) {
        var factory=new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connection);factory.setAcknowledgeMode(AcknowledgeMode.AUTO);
        factory.setAutoStartup(true);factory.setPrefetchCount(p.prefetch());factory.setConcurrentConsumers(p.concurrentConsumers());
        factory.setDefaultRequeueRejected(true);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless().maxAttempts(p.listenerAttempts())
            .backOffOptions(p.listenerBackoffMs(),1.0,p.listenerBackoffMs()).recoverer(recoverer).build());
        return factory;
    }
}
