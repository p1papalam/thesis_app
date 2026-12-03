package kz.thesis.analysis;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.containers.wait.strategy.Wait;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "app.pipeline.enabled=true","app.analysis.mode=mock",
    "app.security.developer-password=integration-developer-password",
    "app.security.collector-password=integration-collector-password"})
@Testcontainers(disabledWithoutDocker=true)
class RabbitPipelineIntegrationTest {
    @Container static PostgreSQLContainer<?> postgres=new PostgreSQLContainer<>("postgres:18");
    @Container static GenericContainer<?> rabbit=new GenericContainer<>("rabbitmq:4.4-management")
        .withEnv("RABBITMQ_DEFAULT_USER","test").withEnv("RABBITMQ_DEFAULT_PASS","test-secret")
        .withEnv("RABBITMQ_DEFAULT_VHOST","thesis").withExposedPorts(5672)
        .waitingFor(Wait.forLogMessage(".*Server startup complete.*",1));
    @DynamicPropertySource static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",postgres::getJdbcUrl);r.add("spring.datasource.username",postgres::getUsername);r.add("spring.datasource.password",postgres::getPassword);
        r.add("spring.rabbitmq.host",rabbit::getHost);r.add("spring.rabbitmq.port",()->rabbit.getMappedPort(5672));
        r.add("spring.rabbitmq.username",()->"test");r.add("spring.rabbitmq.password",()->"test-secret");
    }
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired RabbitTemplate broker;
    @Test void httpToQueuesToMockToDatabaseAndParking() throws Exception {
        String id=UUID.randomUUID().toString();
        String body="""
            {"events":[{"eventId":"%s","occurredAt":"2026-11-19T10:00:00Z","host":"test-host","sourceType":"LINUX","eventType":"demo","payload":{"mockScenario":"alert"}}]}
            """.formatted(id);
        var response=post(body);assertThat(response.statusCode()).isEqualTo(202);
        UUID job=UUID.fromString(json.readTree(response.body()).get("jobId").asText());
        await(()->"COMPLETED".equals(jdbc.queryForObject("SELECT status FROM thesis_analysis_jobs WHERE id=?",String.class,job)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM thesis_alerts WHERE job_id=? AND is_mock",Long.class,job)).isEqualTo(1);
        assertThat(json.readTree(post(body).body()).get("duplicates").asInt()).isEqualTo(1);
        broker.convertAndSend("","analysis.results","invalid-json");
        await(()->broker.execute(channel->channel.messageCount("analysis.dead"))>0);
    }
    private HttpResponse<String> post(String body) throws Exception {
        String auth=Base64.getEncoder().encodeToString("collector:integration-collector-password".getBytes(StandardCharsets.UTF_8));
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1/events/batches"))
            .timeout(Duration.ofSeconds(15)).header("Authorization","Basic "+auth).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.ofString());
    }
    private void await(java.util.function.BooleanSupplier ready) throws Exception {
        long deadline=System.nanoTime()+Duration.ofSeconds(30).toNanos();
        while(!ready.getAsBoolean()) {if(System.nanoTime()>deadline)fail("Pipeline timeout");Thread.sleep(100);}
    }
}
