package project.Devops;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

	private final TaskRepository tasks;
	private final MeterRegistry metrics;

	public TaskController(TaskRepository tasks, MeterRegistry metrics) {
		this.tasks = tasks;
		this.metrics = metrics;
	}

	@GetMapping
	public List<Task> list() {
		return tasks.findAll();
	}

	@GetMapping("/{id}")
	public Task get(@PathVariable String id) {
		return tasks.findById(id).orElseThrow(() -> notFound(id));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Task create(@Valid @RequestBody Task body) {
		Task saved = tasks.save(new Task(null, body.title(), body.done()));
		metrics.counter("tasks.added").increment();
		return saved;
	}

	@PutMapping("/{id}")
	public Task update(@PathVariable String id, @Valid @RequestBody Task body) {
		get(id); // answers 404 when the task does not exist
		return tasks.save(new Task(id, body.title(), body.done()));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable String id) {
		tasks.delete(get(id));
	}

	private static ResponseStatusException notFound(String id) {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Task " + id + " not found");
	}

}
