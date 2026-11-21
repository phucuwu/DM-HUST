package vn.edu.hust.fixtures;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.ConflictException;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/**
 * Test-only endpoints that exercise the shared HTTP conventions. Registered only by tests that
 * import {@link FixtureConfig}, so the OpenAPI emptiness test boots without them.
 */
@RestController
@RequestMapping("/api/fixtures/items")
public class FixtureItemController {

  public record CreateItem(@NotBlank @Size(max = 200) String name) {}

  public record ItemView(UUID id, String name) {
    static ItemView of(FixtureItem item) {
      return new ItemView(item.getId(), item.getName());
    }
  }

  private final FixtureItemRepository repository;

  public FixtureItemController(FixtureItemRepository repository) {
    this.repository = repository;
  }

  @GetMapping
  public ApiResponse<PageResponse<ItemView>> list(@Sortable({"name"}) PageQuery query) {
    return ApiResponse.ok(PageResponse.of(repository.findAll(query.pageable()), ItemView::of));
  }

  @GetMapping("/{id}")
  public ApiResponse<ItemView> get(@PathVariable UUID id) {
    FixtureItem item =
        repository
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    return ApiResponse.ok(ItemView.of(item));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<ItemView> create(@Valid @RequestBody CreateItem request) {
    if (repository.existsByName(request.name())) {
      throw new ConflictException("FIXTURE_NAME_TAKEN", "An item with this name already exists.");
    }
    FixtureItem item = repository.save(new FixtureItem(UUID.randomUUID(), request.name()));
    return ApiResponse.ok(ItemView.of(item), "Created.");
  }

  /** Fails with an internal error whose message must never reach the client. */
  @GetMapping("/boom")
  public ApiResponse<Void> boom(
      @RequestParam(name = "message", defaultValue = "fixture failure") String message) {
    throw new IllegalStateException(message);
  }

  /** Refuses an authenticated caller, as a permission check will. */
  @GetMapping("/forbidden")
  public ApiResponse<Void> forbidden() {
    throw new AccessDeniedException("fixture refusal");
  }

  /** Asks for a status outside the contract; the platform must never answer 422. */
  @PostMapping("/unprocessable")
  public ApiResponse<Void> unprocessable() {
    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "fixture 422");
  }

  /**
   * Validates a parameter through Spring's method validation; a bad value is the caller's fault.
   */
  @GetMapping("/positive")
  public ApiResponse<Integer> positive(@RequestParam @Positive int quantity) {
    return ApiResponse.ok(quantity);
  }

  /** Breaks its own return-value constraint; that is a server bug, never the caller's fault. */
  @NotNull
  @GetMapping("/broken-contract")
  public ApiResponse<Void> brokenContract() {
    return null;
  }
}
