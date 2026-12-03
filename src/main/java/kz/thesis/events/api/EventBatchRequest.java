package kz.thesis.events.api;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
public record EventBatchRequest(@NotEmpty List<@NotNull @Valid EventInput> events) {}
