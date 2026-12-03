package kz.thesis.configuration;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
@ConfigurationProperties("app.query") @Validated
public record QueryProperties(@Min(1) int defaultLimit, @Min(1) int maxLimit) {}
