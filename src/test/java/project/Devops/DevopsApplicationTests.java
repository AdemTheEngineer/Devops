package project.Devops;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Runs the real application against a real Redis started by Testcontainers (needs Docker). */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureMetrics
@AutoConfigureTracing
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class DevopsApplicationTests {

	@Container
	@ServiceConnection(name = "redis")
	static final GenericContainer<?> redis = new GenericContainer<>("redis:8.6-alpine").withExposedPorts(6379);

	@Autowired
	MockMvcTester mvc;

	@Autowired
	TaskRepository tasks;

	@BeforeEach
	void emptyStore() {
		tasks.deleteAll();
	}

	@Test
	void createsThenReadsATask() throws Exception {
		MvcTestResult created = post("{\"title\":\"Write tests\"}");
		assertThat(created).hasStatus(201);
		String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

		assertThat(mvc.get().uri("/api/tasks/{id}", id)).hasStatusOk()
			.bodyJson().extractingPath("$.title").isEqualTo("Write tests");
		assertThat(mvc.get().uri("/api/tasks")).hasStatusOk()
			.bodyJson().extractingPath("$.length()").isEqualTo(1);
	}

	@Test
	void ignoresAnIdSentByTheClient() {
		Task existing = tasks.save(new Task(null, "Original", false));
		assertThat(post("{\"id\":\"" + existing.id() + "\",\"title\":\"Overwrite\"}")).hasStatus(201);
		assertThat(tasks.findById(existing.id())).contains(existing);
	}

	@Test
	void updatesATask() {
		String id = tasks.save(new Task(null, "Ship it", false)).id();
		assertThat(mvc.put().uri("/api/tasks/{id}", id).contentType(MediaType.APPLICATION_JSON)
			.content("{\"title\":\"Ship it\",\"done\":true}")).hasStatusOk();
		assertThat(tasks.findById(id)).contains(new Task(id, "Ship it", true));
	}

	@Test
	void deletesATask() {
		String id = tasks.save(new Task(null, "Old", false)).id();
		assertThat(mvc.delete().uri("/api/tasks/{id}", id)).hasStatus(204);
		assertThat(tasks.existsById(id)).isFalse();
	}

	@Test
	void rejectsInvalidTitles() {
		assertThat(post("{\"title\":\"  \"}")).hasStatus(400);
		assertThat(post("{\"title\":\"" + "x".repeat(201) + "\"}")).hasStatus(400);
		assertThat(post("not json")).hasStatus(400);
		assertThat(tasks.count()).isZero();
	}

	@Test
	void answers404ForUnknownTasks() {
		assertThat(mvc.get().uri("/api/tasks/nope")).hasStatus(404);
		assertThat(mvc.delete().uri("/api/tasks/nope")).hasStatus(404);
		assertThat(mvc.put().uri("/api/tasks/nope").contentType(MediaType.APPLICATION_JSON)
			.content("{\"title\":\"x\"}")).hasStatus(404);
	}

	@Test
	void logsEachRequestAsJsonWithATraceId(CapturedOutput output) {
		mvc.get().uri("/api/tasks/nope").exchange();
		String line = output.getOut().lines().filter(l -> l.contains("request completed")).findFirst().orElseThrow();
		assertThat((String) JsonPath.read(line, "$.path")).isEqualTo("/api/tasks/nope");
		assertThat((int) JsonPath.read(line, "$.status")).isEqualTo(404);
		assertThat((String) JsonPath.read(line, "$.traceId")).hasSize(32);
	}

	@Test
	void exposesHealthAndMetrics() {
		post("{\"title\":\"Count me\"}");
		assertThat(mvc.get().uri("/actuator/health/readiness")).hasStatusOk();
		assertThat(mvc.get().uri("/actuator/prometheus")).hasStatusOk()
			.bodyText().contains("http_server_requests_seconds_count", "tasks_added_total");
		assertThat(mvc.get().uri("/actuator/env")).hasStatus(404);
	}

	@Test
	void setsSecurityHeaders() {
		assertThat(mvc.get().uri("/api/tasks")).headers()
			.hasValue("X-Content-Type-Options", "nosniff")
			.hasValue("Cross-Origin-Resource-Policy", "same-origin");
	}

	private MvcTestResult post(String json) {
		return mvc.post().uri("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

}
