package kz.thesis.analysis;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.time.*;
import java.util.*;
import kz.thesis.analysis.application.port.*;
import kz.thesis.analysis.infrastructure.mock.MockAnalysisEngine;
import kz.thesis.configuration.*;
import kz.thesis.events.application.*;
import kz.thesis.events.application.port.IngestEventsUseCase;
import kz.thesis.events.domain.*;
import kz.thesis.shared.outbox.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest(properties={"app.security.developer-password=integration-developer-password","app.security.collector-password=integration-collector-password"})
@EnabledIfSystemProperty(named="embedded.pg.tests",matches="true")
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class EmbeddedPipelineIntegrationTest {
    static EmbeddedPostgres postgres;
    static final UUID LEGACY=UUID.fromString("03b62039-6965-4375-be9d-073df509e261");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) throws Exception {
        postgres=EmbeddedPostgres.builder().setServerConfig("unix_socket_directories", "").start();
        var source=postgres.getPostgresDatabase();
        Flyway.configure().dataSource(source).table("thesis_java_schema_history")
            .locations("classpath:db/migration").target("1").load().migrate();
        new JdbcTemplate(source).update("INSERT INTO thesis_incidents(id,title,status,created_at) VALUES (?,'old incident','OPEN',now())",LEGACY);
        String url; try(var c=source.getConnection()) {url=c.getMetaData().getURL();}
        r.add("spring.datasource.url",()->url);
        r.add("spring.datasource.username",()->"postgres");r.add("spring.datasource.password",()->"");
    }
    @AfterAll static void stop() throws Exception {if(postgres!=null)postgres.close();}
    @Autowired JdbcTemplate jdbc;
    @Autowired IngestEventsUseCase ingest;
    @Autowired AnalysisInputReader reader;
    @Autowired MockAnalysisEngine engine;
    @Autowired HandleAnalysisResultUseCase results;
    @Autowired OutboxStore outbox;
    @Test void upgradePreservesLegacyDataAndAddsProvenance() {
        assertThat(jdbc.queryForObject("SELECT is_mock FROM thesis_incidents WHERE id=?",Boolean.class,LEGACY)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_java_schema_history WHERE success AND version IN ('1','2','3')",Long.class)).isEqualTo(3);
    }
    private UUID submit(String scenario) {
        UUID collector=UUID.randomUUID();
        return ingest.ingest(new IngestEventsCommand(collector,List.of(new SecurityEvent(collector,UUID.randomUUID(),Instant.EPOCH,
            "host",SourceType.LINUX,"demo","{\"mockScenario\":\""+scenario+"\"}")))).jobId();
    }
    @Test void normalAndFailureProduceNoIncidentButCompleteJobs() {
        for(String scenario:List.of("normal","error")) {
            UUID job=submit(scenario);var r=engine.analyze(reader.load(job));results.handle(r);
            assertThat(jdbc.queryForObject("SELECT status FROM thesis_analysis_jobs WHERE id=?",String.class,job)).isEqualTo(r.status().name());
            assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_alerts WHERE job_id=?",Long.class,job)).isZero();
        }
    }
    @Test void alertIsStoredOnceAndRejectsConflictingReplay() {
        UUID job=submit("alert");var r=engine.analyze(reader.load(job));results.handle(r);results.handle(r);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_alerts WHERE job_id=? AND is_mock",Long.class,job)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_incident_alerts ia JOIN thesis_alerts a ON a.id=ia.alert_id WHERE a.job_id=?",Long.class,job)).isEqualTo(1);
        var conflict=new kz.thesis.analysis.contract.AnalysisResult(UUID.randomUUID(),r.jobId(),r.modelVersion(),r.producer(),r.status(),r.completedAt(),r.findings(),null);
        assertThatThrownBy(()->results.handle(conflict)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void leaseExcludesOtherRelayAndCanBeRetriedAfterExpiry() {
        UUID job=submit("normal");
        UUID owner=UUID.randomUUID();var now=Instant.now();
        var claimed=outbox.claim(owner,now,Duration.ofSeconds(10),100);
        assertThat(claimed).anyMatch(m->m.payloadJson().contains(job.toString()));
        assertThat(outbox.claim(UUID.randomUUID(),now,Duration.ofSeconds(10),100)).isEmpty();
        var reclaimed=outbox.claim(UUID.randomUUID(),now.plusSeconds(11),Duration.ofSeconds(10),100);
        assertThat(reclaimed).hasSameSizeAs(claimed);
    }
    @Test void invalidEvidenceRollsBackEntireResult() {
        UUID job=submit("alert");var r=engine.analyze(reader.load(job));var f=r.findings().getFirst();
        var bad=new kz.thesis.analysis.contract.AnalysisResult(r.messageId(),job,r.modelVersion(),r.producer(),r.status(),r.completedAt(),
            List.of(new kz.thesis.analysis.contract.AnalysisResult.Finding(f.findingId(),List.of(UUID.randomUUID()),f.severity(),f.title(),f.explanation())),null);
        assertThatThrownBy(()->results.handle(bad)).isInstanceOf(IllegalArgumentException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_analysis_results WHERE job_id=?",Long.class,job)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_inbox WHERE job_id=?",Long.class,job)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_alerts WHERE job_id=?",Long.class,job)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM thesis_analysis_jobs WHERE id=?",String.class,job)).isEqualTo("QUEUED");
    }
}
