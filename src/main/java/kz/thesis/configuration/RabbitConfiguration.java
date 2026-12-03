package kz.thesis.configuration;
import java.util.Map;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.*;
@Configuration
public class RabbitConfiguration {
    @Bean public Declarables queues(AppProperties properties) {
        var p=properties.messaging();
        return new Declarables(
            new Queue(p.jobsQueue(),true,false,false,Map.of("x-queue-type",p.queueType())),
            new Queue(p.resultsQueue(),true,false,false,Map.of("x-queue-type",p.queueType())),
            new Queue(p.deadQueue(),true,false,false,Map.of("x-queue-type",p.queueType())));
    }
}
