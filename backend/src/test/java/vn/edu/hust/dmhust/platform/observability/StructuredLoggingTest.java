package vn.edu.hust.dmhust.platform.observability;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.logging.LogFile;
import org.springframework.boot.logging.LoggingInitializationContext;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class StructuredLoggingTest {

  private static final Logger LOG = LoggerFactory.getLogger(StructuredLoggingTest.class);
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @AfterEach
  void resetLogging() {
    MDC.clear();
    MockEnvironment env = new MockEnvironment();
    LoggingSystem system = LoggingSystem.get(getClass().getClassLoader());
    system.cleanUp();
    system.beforeInitialize();
    system.initialize(new LoggingInitializationContext(env), null, (LogFile) null);
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void nonLocalProfileOutputsStructuredJsonWithCorrelationIds(CapturedOutput output)
      throws Exception {
    initializeLogging("prod");

    MDC.put(RequestCorrelationFilter.MDC_REQUEST_ID, "req-json-123");
    MDC.put(RequestCorrelationFilter.MDC_TRACE_ID, "trace-json-456");
    LOG.info("structured log probe");

    String jsonLine =
        output
            .getOut()
            .lines()
            .filter(line -> line.contains("structured log probe"))
            .findFirst()
            .orElseThrow();

    JsonNode node = MAPPER.readTree(jsonLine);
    assertThat(node.path("message").asText()).isEqualTo("structured log probe");
    assertThat(node.path("requestId").asText()).isEqualTo("req-json-123");
    assertThat(node.path("traceId").asText()).isEqualTo("trace-json-456");
    assertThat(node.path("log").path("level").asText()).isEqualTo("INFO");
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void localProfileOutputsReadableConsoleLineWithCorrelationIds(CapturedOutput output) {
    initializeLogging("local");

    MDC.put(RequestCorrelationFilter.MDC_REQUEST_ID, "req-local-123");
    MDC.put(RequestCorrelationFilter.MDC_TRACE_ID, "trace-local-456");
    LOG.info("readable local probe");

    String line =
        output
            .getOut()
            .lines()
            .filter(l -> l.contains("readable local probe"))
            .findFirst()
            .orElseThrow();

    assertThat(line).doesNotStartWith("{");
    assertThat(line).contains("req:req-local-123");
    assertThat(line).contains("trace:trace-local-456");
  }

  private void initializeLogging(String profile) {
    MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", profile);
    LoggingSystem system = LoggingSystem.get(getClass().getClassLoader());
    system.cleanUp();
    system.beforeInitialize();
    system.initialize(new LoggingInitializationContext(env), null, (LogFile) null);
  }
}
