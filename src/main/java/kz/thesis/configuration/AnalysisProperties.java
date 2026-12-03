package kz.thesis.configuration;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import kz.thesis.analysis.contract.AnalysisResult.Severity;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
@ConfigurationProperties("app.analysis")
@Validated
public record AnalysisProperties(@NotNull Mode mode, @Valid @NotNull Mock mock) {
    public enum Mode { MOCK, EXTERNAL }
    public record Mock(@NotBlank String scenarioField, @NotBlank String alertValue, @NotBlank String errorValue,
        @NotBlank String errorCode, @NotBlank String title, @NotBlank String explanation, @NotNull Severity severity) {}
}
