package vn.edu.hust.dmhust.fixture;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Test-only endpoints that exercise the shared HTTP conventions. Registered only when {@code
 * dms.test.fixtures.enabled=true}, so the OpenAPI emptiness test can boot without them.
 */
@RestController
@RequestMapping("/api/fixtures/items")
@ConditionalOnProperty(name = "dms.test.fixtures.enabled", havingValue = "true")
public class FixtureItemController {

  public record CreateItem(@NotBlank @Size(max = 200) String name) {}

  private final FixtureItemRepository repository;

  public FixtureItemController(FixtureItemRepository repository) {
    this.repository = repository;
  }

  @GetMapping
  public List<Map<String, Object>> list() {
    return repository.findAll().stream()
        .map(i -> Map.<String, Object>of("id", i.getId(), "name", i.getName()))
        .toList();
  }

  @GetMapping("/{id}")
  public Map<String, Object> get(@PathVariable UUID id) {
    FixtureItem item =
        repository
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    return Map.of("id", item.getId(), "name", item.getName());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> create(@Valid @RequestBody CreateItem request) {
    FixtureItem item = repository.save(new FixtureItem(UUID.randomUUID(), request.name()));
    return Map.of("id", item.getId(), "name", item.getName());
  }

  @GetMapping("/boom")
  public Map<String, Object> boom() {
    throw new IllegalStateException("fixture failure");
  }
}
