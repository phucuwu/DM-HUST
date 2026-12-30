package vn.edu.hust.dmhust.support.apicoverage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultHandler;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Writes one JSON line per MockMvc request: the running test, the method, the matched route pattern
 * (or {@code UNMATCHED} when a filter answered before any handler matched, as for 401 and 403),
 * the status, the request content type and the request URI (S3-F21, data-model "Recorded
 * call"). The report generator keeps only the lines of tests that passed (AC-S3-F21-002-04).
 */
// TRACE: US-S3-F21-002 AC-S3-F21-002-01 AC-S3-F21-002-04
public final class ApiCallRecorder implements ResultHandler {

  static final String UNMATCHED = "UNMATCHED";

  private final Path file;

  public ApiCallRecorder(Path file) {
    this.file = file;
  }

  /** {@code target/api-coverage/calls-<pid>.jsonl} of the module being built. */
  public static ApiCallRecorder forThisJvm() {
    Path target =
        Files.isDirectory(Path.of("backend")) ? Path.of("backend", "target") : Path.of("target");
    return new ApiCallRecorder(
        target
            .resolve("api-coverage")
            .resolve("calls-" + ProcessHandle.current().pid() + ".jsonl"));
  }

  // TRACE: US-S3-F21-002 AC-S3-F21-002-01 AC-S3-F21-002-04
  @Override
  public void handle(MvcResult result) {
    var request = result.getRequest();
    Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
    write(
        line(
            CurrentTest.id(),
            request.getMethod(),
            pattern == null ? UNMATCHED : pattern.toString(),
            result.getResponse().getStatus(),
            request.getContentType(),
            request.getRequestURI()));
  }

  static String line(
      String test, String method, String pattern, int status, String contentType, String uri) {
    return "{\"testId\":"
        + quote(test)
        + ",\"method\":"
        + quote(method)
        + ",\"pattern\":"
        + quote(pattern)
        + ",\"status\":"
        + status
        + ",\"contentType\":"
        + quote(contentType)
        + ",\"uri\":"
        + quote(uri)
        + "}";
  }

  private synchronized void write(String line) {
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(
          file,
          line + "\n",
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String quote(String value) {
    if (value == null) {
      return "null";
    }
    StringBuilder out = new StringBuilder("\"");
    for (char c : value.toCharArray()) {
      switch (c) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        default -> {
          if (c < 0x20) {
            out.append(String.format("\\u%04x", (int) c));
          } else {
            out.append(c);
          }
        }
      }
    }
    return out.append('"').toString();
  }
}
