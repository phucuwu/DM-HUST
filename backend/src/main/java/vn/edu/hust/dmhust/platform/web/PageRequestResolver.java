package vn.edu.hust.dmhust.platform.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Resolves a {@link PageQuery} from {@code page}, {@code size} and {@code sort}
 * (contracts/platform-http.md, APISPEC §7):
 *
 * <ul>
 *   <li>{@code page} ≥ 0, default 0; {@code size} 1–100, default 20;
 *   <li>{@code sort} is {@code field,asc} or {@code field,desc}, repeatable, with {@code field}
 *       from the endpoint's {@link Sortable} list only;
 *   <li>the endpoint's unique tie-breaker is appended last, ascending, unless already present.
 * </ul>
 *
 * Every violation is collected and answered with 400 {@code VALIDATION_FAILED}.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-04
public class PageRequestResolver implements HandlerMethodArgumentResolver {

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return PageQuery.class.equals(parameter.getParameterType());
  }

  @Override
  public PageQuery resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer mavContainer,
      NativeWebRequest request,
      WebDataBinderFactory binderFactory) {
    List<ApiError.FieldError> errors = new ArrayList<>();
    int page = integer(request.getParameter("page"), "page", 0, 0, Integer.MAX_VALUE, errors);
    int size =
        integer(
            request.getParameter("size"),
            "size",
            PageQuery.DEFAULT_SIZE,
            1,
            PageQuery.MAX_SIZE,
            errors);

    Sortable sortable = parameter.getParameterAnnotation(Sortable.class);
    Set<String> allowed = sortable == null ? Set.of() : Set.of(sortable.value());
    String tieBreaker = sortable == null ? null : sortable.tieBreaker();

    List<Sort.Order> orders = new ArrayList<>();
    String[] sorts = request.getParameterValues("sort");
    if (sorts != null) {
      for (String sort : sorts) {
        Sort.Order order = order(sort, allowed, errors);
        if (order != null) {
          orders.add(order);
        }
      }
    }
    if (!errors.isEmpty()) {
      throw new InvalidRequestException(errors);
    }
    if (tieBreaker != null
        && !tieBreaker.isBlank()
        && orders.stream().noneMatch(o -> o.getProperty().equals(tieBreaker))) {
      orders.add(Sort.Order.asc(tieBreaker));
    }
    return new PageQuery(page, size, Sort.by(orders));
  }

  private static Sort.Order order(
      String sort, Set<String> allowed, List<ApiError.FieldError> errors) {
    String[] parts = sort.split(",", -1);
    if (parts.length != 2) {
      errors.add(
          new ApiError.FieldError("sort", "INVALID_FORMAT", "Must be field,asc or field,desc."));
      return null;
    }
    String field = parts[0].trim();
    String direction = parts[1].trim();
    if (!allowed.contains(field)) {
      errors.add(new ApiError.FieldError("sort", "NOT_ALLOWED", "This field cannot be sorted."));
      return null;
    }
    if (direction.equalsIgnoreCase("asc")) {
      return Sort.Order.asc(field);
    }
    if (direction.equalsIgnoreCase("desc")) {
      return Sort.Order.desc(field);
    }
    errors.add(new ApiError.FieldError("sort", "INVALID_FORMAT", "Direction must be asc or desc."));
    return null;
  }

  private static int integer(
      String raw, String name, int fallback, int min, int max, List<ApiError.FieldError> errors) {
    if (raw == null || raw.isBlank()) {
      return fallback;
    }
    int value;
    try {
      value = Integer.parseInt(raw.trim());
    } catch (NumberFormatException e) {
      errors.add(new ApiError.FieldError(name, "TYPE_MISMATCH", "Must be a whole number."));
      return fallback;
    }
    if (value < min || value > max) {
      errors.add(
          new ApiError.FieldError(
              name,
              "OUT_OF_RANGE",
              max == Integer.MAX_VALUE
                  ? "Must be at least " + min + "."
                  : "Must be between " + min + " and " + max + "."));
      return fallback;
    }
    return value;
  }
}
