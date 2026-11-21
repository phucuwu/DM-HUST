package vn.edu.hust.dmhust.platform.web;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * The {@code data} of a paginated success envelope (contracts/platform-http.md, APISPEC §4.4). A
 * page beyond the last has empty {@code items} and correct totals.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-04
@JsonPropertyOrder({"items", "page", "size", "totalElements", "totalPages"})
@Schema(name = "PageResponse", description = "One page of a collection.")
public record PageResponse<T>(
    @Schema(description = "The rows of this page, possibly empty.") List<T> items,
    @Schema(description = "Zero-based page number.") int page,
    @Schema(description = "Requested page size, 1 to 100.") int size,
    @Schema(description = "Number of rows in the whole collection.") long totalElements,
    @Schema(description = "Number of pages in the whole collection.") int totalPages) {

  public PageResponse {
    items = List.copyOf(items);
  }

  // TRACE: US-S1-F01-003 AC-S1-F01-003-04
  public static <T> PageResponse<T> of(Page<T> page) {
    return of(page, Function.identity());
  }

  public static <E, T> PageResponse<T> of(Page<E> page, Function<? super E, ? extends T> mapper) {
    List<T> items = page.getContent().stream().<T>map(mapper).toList();
    return new PageResponse<>(
        items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
  }
}
