package vn.edu.hust.dmhust.support.apicoverage;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Keeps the unique ID of the running test method so that {@link ApiCallRecorder} can attribute each
 * request (S3-F21, AC-S3-F21-002-04). Auto-registered for every test through {@code
 * junit-platform.properties}. Worker threads started by a test inherit the ID.
 */
public final class CurrentTest implements BeforeEachCallback, AfterEachCallback {

  private static final InheritableThreadLocal<String> ID = new InheritableThreadLocal<>();

  @Override
  public void beforeEach(ExtensionContext context) {
    ID.set(context.getUniqueId());
  }

  @Override
  public void afterEach(ExtensionContext context) {
    ID.remove();
  }

  /** The running test's JUnit unique ID, or {@code null} outside a test method. */
  public static String id() {
    return ID.get();
  }

  static void set(String id) {
    if (id == null) {
      ID.remove();
    } else {
      ID.set(id);
    }
  }
}
