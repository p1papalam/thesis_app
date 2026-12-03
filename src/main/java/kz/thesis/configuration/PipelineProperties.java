package kz.thesis.configuration;
import jakarta.validation.constraints.*;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
@ConfigurationProperties("app.pipeline")
@Validated
public record PipelineProperties(boolean enabled, @Min(100) long relayDelayMs, @Min(1) @Max(100) int relayBatchSize,
        Duration leaseDuration, Duration retryBackoff, @Min(1) @Max(10) int listenerAttempts,
        @Min(1) long listenerBackoffMs, @Min(1) int prefetch, @Min(1) @Max(10) int concurrentConsumers) {
    public PipelineProperties {
        if (leaseDuration==null || leaseDuration.isNegative() || leaseDuration.isZero()
            || retryBackoff==null || retryBackoff.isNegative()) throw new IllegalArgumentException("Invalid pipeline durations");
    }
}
