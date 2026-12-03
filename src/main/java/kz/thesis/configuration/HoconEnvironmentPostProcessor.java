package kz.thesis.configuration;
import com.typesafe.config.*;
import java.io.File;
import java.util.LinkedHashMap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.*;

/** Bootstrap names are fixed; deployment values live in application.conf. */
public final class HoconEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    @Override public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Config config = ConfigFactory.parseResources("application.conf");
        String external = environment.getProperty("app.config-file");
        if (external == null) external = environment.getProperty("APP_CONFIG_FILE");
        if (external != null && !external.isBlank()) {
            config = ConfigFactory.parseFile(new File(external),
                    ConfigParseOptions.defaults().setAllowMissing(false)).withFallback(config);
        }
        config = config.resolve();
        var values = new LinkedHashMap<String, Object>();
        config.entrySet().forEach(e -> values.put(e.getKey(), e.getValue().unwrapped()));
        // CLI, system properties and environment remain higher-priority overrides.
        environment.getPropertySources().addLast(new MapPropertySource("application.conf", values));
    }
    @Override public int getOrder() { return Ordered.HIGHEST_PRECEDENCE + 20; }
}
