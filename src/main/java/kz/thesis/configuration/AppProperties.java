package kz.thesis.configuration;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
@ConfigurationProperties("app")
@Validated
public record AppProperties(@Valid @NotNull Api api, @Valid @NotNull Ingestion ingestion,
        @Valid @NotNull Messaging messaging, @Valid @NotNull Security security) {
    public record Api(@NotBlank String eventsPath, @NotBlank String jobsPath, @NotBlank String incidentsPath) {}
    public record Ingestion(@Min(1) int maxBatchSize, @Min(1) int maxBodyBytes,
            @Min(1) int maxPayloadBytes, @Min(1) int maxTextLength, @NotBlank String modelVersion) {}
    public record Messaging(@NotBlank String jobsQueue, @NotBlank String resultsQueue,
            @NotBlank String deadQueue, @NotNull String exchange, @NotBlank String queueType,
            @NotNull Duration confirmTimeout) {}
    public record Security(@NotBlank String developerUsername, @NotBlank String developerPassword,
            @NotBlank String collectorUsername, @NotBlank String collectorPassword, @NotNull UUID collectorId,
            @NotBlank String developerRole, @NotBlank String collectorRole) {}
}
