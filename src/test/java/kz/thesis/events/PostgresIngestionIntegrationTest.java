package kz.thesis.events;
import java.time.Instant;
import java.util.*;
import kz.thesis.events.application.*;
import kz.thesis.events.application.port.IngestEventsUseCase;
import kz.thesis.events.domain.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest(properties={
    "app.security.developer-password=integration-developer-password",
    "app.security.collector-password=integration-collector-password"})
@Testcontainers(disabledWithoutDocker=true)
class PostgresIngestionIntegrationTest {
    @Container static PostgreSQLContainer<?> postgres=new PostgreSQLContainer<>("postgres:18");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",postgres::getJdbcUrl);
        r.add("spring.datasource.username",postgres::getUsername);
        r.add("spring.datasource.password",postgres::getPassword);
    }
    @Autowired IngestEventsUseCase ingest;
    @Autowired JdbcTemplate jdbc;
    @BeforeEach void reset() {
        jdbc.execute("TRUNCATE thesis_event_batches CASCADE");
        jdbc.execute("TRUNCATE thesis_outbox");
    }
    private SecurityEvent event(UUID collector, UUID id, String host) {
        return new SecurityEvent(collector,id,Instant.EPOCH,host,SourceType.WINDOWS,"login.failure","{\"user\":\"admin\"}");
    }
    @Test void deduplicationAndConflictingDuplicateRollBackWholeBatch() {
        var collector=UUID.randomUUID(); var id=UUID.randomUUID();
        var first=ingest.ingest(new IngestEventsCommand(collector,List.of(event(collector,id,"h1"))));
        var duplicate=ingest.ingest(new IngestEventsCommand(collector,List.of(event(collector,id,"h1"))));
        assertThat(first.accepted()).isEqualTo(1);
        assertThat(duplicate.duplicates()).isEqualTo(1);
        assertThat(duplicate.jobId()).isNull();
        long batches=jdbc.queryForObject("SELECT count(*) FROM thesis_event_batches",Long.class);
        assertThatThrownBy(()->ingest.ingest(new IngestEventsCommand(collector,List.of(
            event(collector,UUID.randomUUID(),"new"),event(collector,id,"changed")))))
            .isInstanceOf(kz.thesis.shared.api.ApiException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_events",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_event_batches",Long.class)).isEqualTo(batches);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_analysis_jobs",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_outbox",Long.class)).isEqualTo(1);
    }
}
