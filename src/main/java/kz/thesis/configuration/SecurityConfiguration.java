package kz.thesis.configuration;
import org.springframework.context.annotation.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
public class SecurityConfiguration {
    @Bean public UserDetailsService users(AppProperties properties) {
        var p = properties.security();
        if (p.developerUsername().equals(p.collectorUsername())) throw new IllegalArgumentException("Distinct users required");
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return new InMemoryUserDetailsManager(
            User.withUsername(p.developerUsername()).password(encoder.encode(p.developerPassword())).roles(p.developerRole()).build(),
            User.withUsername(p.collectorUsername()).password(encoder.encode(p.collectorPassword())).roles(p.collectorRole()).build());
    }
    @Bean public SecurityFilterChain security(HttpSecurity http, AppProperties properties) throws Exception {
        var p = properties;
        return http
            // Only the credential-authenticated machine ingestion endpoint is CSRF-exempt.
            .csrf(c -> c.ignoringRequestMatchers(p.api().eventsPath()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers(p.api().eventsPath()).hasRole(p.security().collectorRole())
                .anyRequest().hasRole(p.security().developerRole()))
            .httpBasic(Customizer.withDefaults()).build();
    }
}
