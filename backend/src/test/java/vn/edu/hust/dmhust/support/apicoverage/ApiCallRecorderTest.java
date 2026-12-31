package vn.edu.hust.dmhust.support.apicoverage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.HandlerMapping;

class ApiCallRecorderTest {

  @Tag("AC-S3-F21-002-04")
  @Test
  void recordsTheMatchedPatternNotTheConcreteUrlAndTheRunningTest(@TempDir Path dir)
      throws Exception {
    Path file = dir.resolve("calls.jsonl");
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/rooms/42/status");
    request.setAttribute(
        HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/rooms/{roomId}/status");
    request.setContentType("application/json");
    MockHttpServletResponse response = new MockHttpServletResponse();
    response.setStatus(403);

    new ApiCallRecorder(file).handle(result(request, response));

    String line = Files.readString(file).trim();
    assertThat(line)
        .contains("\"method\":\"POST\"")
        .contains("\"pattern\":\"/api/rooms/{roomId}/status\"")
        .contains("\"status\":403")
        .contains("\"contentType\":\"application/json\"")
        .contains("\"uri\":\"/api/rooms/42/status\"")
        .contains("\"testId\":\"[engine:junit-jupiter]");
  }

  @Tag("AC-S3-F21-002-04")
  @Test
  void anUnmatchedRequestIsRecordedAsUnmatched(@TempDir Path dir) throws Exception {
    Path file = dir.resolve("calls.jsonl");
    MockHttpServletResponse response = new MockHttpServletResponse();
    response.setStatus(404);
    new ApiCallRecorder(file)
        .handle(result(new MockHttpServletRequest("GET", "/api/nowhere"), response));
    assertThat(Files.readString(file)).contains("\"pattern\":\"UNMATCHED\"");
  }

  @Tag("AC-S3-F21-002-04")
  @Test
  void aWorkerThreadInheritsTheTestId() throws Exception {
    String mine = CurrentTest.id();
    AtomicReference<String> seen = new AtomicReference<>();
    Thread worker = new Thread(() -> seen.set(CurrentTest.id()));
    worker.start();
    worker.join();
    assertThat(mine).isNotNull();
    assertThat(seen.get()).isEqualTo(mine);
  }

  private static MvcResult result(
      MockHttpServletRequest request, MockHttpServletResponse response) {
    return (MvcResult)
        java.lang.reflect.Proxy.newProxyInstance(
            MvcResult.class.getClassLoader(),
            new Class<?>[] {MvcResult.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "getRequest" -> request;
                  case "getResponse" -> response;
                  default -> null;
                });
  }
}
