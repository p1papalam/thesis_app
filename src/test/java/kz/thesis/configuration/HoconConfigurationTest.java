package kz.thesis.configuration;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;
class HoconConfigurationTest {
    @TempDir Path temp;
    @Test void loadsNestedValuesAndExternalOverrideWhilePreservingEnvironmentPriority() throws Exception {
        Path external=temp.resolve("deployment.conf");
        Files.writeString(external,"server.port=9090\napp.ingestion.max-batch-size=17");
        var env=new MockEnvironment().withProperty("app.config-file",external.toString()).withProperty("server.port","9091");
        new HoconEnvironmentPostProcessor().postProcessEnvironment(env,new SpringApplication());
        assertThat(env.getProperty("server.port")).isEqualTo("9091");
        assertThat(env.getProperty("app.ingestion.max-batch-size",Integer.class)).isEqualTo(17);
        assertThat(env.getProperty("spring.datasource.url")).startsWith("jdbc:postgresql:");
        var bound=org.springframework.boot.context.properties.bind.Binder.get(env)
            .bind("app",AppProperties.class).get();
        assertThat(bound.ingestion().maxBatchSize()).isEqualTo(17);
        assertThat(bound.messaging().confirmTimeout()).isEqualTo(java.time.Duration.ofSeconds(5));
    }
    @Test void explicitlyMissingExternalConfigFails() {
        var env=new MockEnvironment().withProperty("app.config-file",temp.resolve("missing.conf").toString());
        assertThatThrownBy(()->new HoconEnvironmentPostProcessor().postProcessEnvironment(env,new SpringApplication()))
            .isInstanceOf(com.typesafe.config.ConfigException.class);
    }
}
