package kz.thesis.configuration;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.context.annotation.*;
@Configuration
public class CoreConfiguration {
    @Bean public Clock clock() { return Clock.systemUTC(); }
    @Bean public Supplier<UUID> ids() { return UUID::randomUUID; }
}
