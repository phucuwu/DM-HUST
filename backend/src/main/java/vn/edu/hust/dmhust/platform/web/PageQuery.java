package vn.edu.hust.dmhust.platform.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Validated paging parameters of one request, resolved by {@link PageRequestResolver}. The sort
 * always ends with the endpoint's unique tie-breaker, so equal keys come back in a stable order.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-04
public record PageQuery(int page, int size, Sort sort) {

  public static final int DEFAULT_SIZE = 20;
  public static final int MAX_SIZE = 100;

  public Pageable pageable() {
    return PageRequest.of(page, size, sort);
  }
}
