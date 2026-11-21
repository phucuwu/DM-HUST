package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The fields an edit changed, with their old and new values, for the audit row. An empty set means
 * the request was a no-op: 200 "No change" and no audit row (DA-11).
 */
public final class Changes {

  private final Map<String, Object> oldValues = new LinkedHashMap<>();
  private final Map<String, Object> newValues = new LinkedHashMap<>();

  /** Records {@code field} when the value differs; returns whether it did. */
  public boolean put(String field, Object oldValue, Object newValue) {
    if (Objects.equals(oldValue, newValue)) {
      return false;
    }
    oldValues.put(field, oldValue);
    newValues.put(field, newValue);
    return true;
  }

  public boolean isEmpty() {
    return newValues.isEmpty();
  }

  public boolean contains(String field) {
    return newValues.containsKey(field);
  }

  public Map<String, Object> oldValues() {
    return Collections.unmodifiableMap(oldValues);
  }

  public Map<String, Object> newValues() {
    return Collections.unmodifiableMap(newValues);
  }
}
