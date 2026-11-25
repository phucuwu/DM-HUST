package vn.edu.hust.dmhust.modules.housing.api;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;

/**
 * An edit body that tells an omitted field from an explicit {@code null} (contract addendum "Edits
 * and field lengths", agreed 2026-11-21): omitted leaves the field unchanged; {@code null} on a
 * required field is 400; text is trimmed before its length is checked.
 */
abstract class PatchRequest {

  private static final Object EXPLICIT_NULL = new Object();

  private final Set<String> given = new LinkedHashSet<>();
  private final Set<String> nulls = new LinkedHashSet<>();

  /**
   * Records that a forbidden field was sent, turning an explicit {@code null} into a non-null
   * sentinel so {@link FieldNotEditable} rejects it instead of treating it as omitted.
   */
  Object forbidden(Object value) {
    return value == null ? EXPLICIT_NULL : value;
  }

  /** Records that {@code field} was sent, and returns {@code value} trimmed. */
  String text(String field, String value) {
    given.add(field);
    if (value == null) {
      nulls.add(field);
      return null;
    }
    return value.strip();
  }

  BigDecimal number(String field, BigDecimal value) {
    given.add(field);
    if (value == null) {
      nulls.add(field);
    }
    return value;
  }

  boolean given(String field) {
    return given.contains(field);
  }

  /** 400 when any of {@code required} was sent as an explicit {@code null}. */
  void rejectNulls(String... required) {
    List<ApiError.FieldError> details =
        List.of(required).stream()
            .filter(nulls::contains)
            .map(f -> new ApiError.FieldError(f, "NOT_NULL", "Cannot be null; omit it to keep it."))
            .toList();
    if (!details.isEmpty()) {
      throw new InvalidRequestException(details);
    }
  }

  static Integer intValue(BigDecimal value) {
    return value == null ? null : value.intValueExact();
  }
}
