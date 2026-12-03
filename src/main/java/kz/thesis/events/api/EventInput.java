package kz.thesis.events.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;
import kz.thesis.events.domain.SourceType;
public record EventInput(@NotNull UUID eventId, @NotNull Instant occurredAt, @NotBlank String host,
        @NotNull SourceType sourceType, @NotBlank String eventType, @NotNull JsonNode payload) {}
