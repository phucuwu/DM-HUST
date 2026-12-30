package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.system.JourneySupport.Route;
import vn.edu.hust.dmhust.system.JourneySupport.StepLog;

/**
 * TC-S3-F22-001-25 (tooling, not counted in the pass rate): a journey step whose route does not
 * exist is aborted, which JUnit reports SKIPPED, and is logged BLOCKED with every dependant; it is
 * never logged PASS. The check runs against this application's real request mappings, on a log file
 * of its own so the release report's {@code steps.json} is untouched.
 */
class JourneyBlockedStepIT extends SystemIT {

  @TempDir Path dir;

  @Test
  @Tag("AC-S3-F22-001-07")
  void aStepWithAMissingRouteIsSkippedAndLoggedBlockedWithItsDependantsAndNeverPassed()
      throws Exception {
    // TC-S3-F22-001-25
    Path file = dir.resolve("steps.json");
    StepLog log = new StepLog(file, JourneySupport.CATALOGUE);
    JourneySupport support = new JourneySupport(log, mappings, clock, null);
    Route existing = new Route("GET", "/api/me/notices");
    Route wrongMethod = new Route("DELETE", "/api/me/notices");
    Route absent = new Route("POST", "/api/system-test/no-such-route/{id}");

    // The check is not vacuous: a mapped route is found, with any variable name; a mapped path
    // under another method and an unmapped path are not.
    assertThat(support.routeExists(existing)).isTrue();
    assertThat(support.routeExists(new Route("POST", "/api/me/notices/{x}/read"))).isTrue();
    assertThat(support.routeExists(wrongMethod)).isFalse();
    assertThat(support.missing(existing, wrongMethod, absent)).containsExactly(wrongMethod, absent);

    // A step with every route present goes on and logs nothing by itself.
    support.requireRoutes(JourneySupport.TC_01, existing);
    assertThat(Files.exists(file)).isFalse();

    // A step with a missing route is aborted: JUnit maps TestAbortedException to SKIPPED.
    assertThatThrownBy(() -> support.requireRoutes(JourneySupport.TC_06, existing, absent))
        .isInstanceOf(TestAbortedException.class)
        .hasMessageContaining("BLOCKED")
        .hasMessageContaining(absent.toString());

    Map<String, JsonNode> entries = read(file);
    List<String> expected =
        List.of(
            JourneySupport.TC_06,
            JourneySupport.TC_07,
            JourneySupport.TC_08,
            JourneySupport.TC_11,
            JourneySupport.TC_12,
            JourneySupport.TC_13,
            JourneySupport.TC_23);
    assertThat(entries.keySet()).containsExactlyInAnyOrderElementsOf(expected);
    for (String id : expected) {
      JsonNode entry = entries.get(id);
      assertThat(entry.get("outcome").asText()).as(id).isEqualTo("BLOCKED");
      assertThat(entry.get("missing").get(0).asText()).as(id).isEqualTo(absent.toString());
      assertThat(entry.get("step").asText()).isEqualTo(JourneySupport.CATALOGUE.get(id).step());
      List<String> dependsOn = new ArrayList<>();
      entry.get("depends_on").forEach(d -> dependsOn.add(d.asText()));
      assertThat(dependsOn).isEqualTo(JourneySupport.CATALOGUE.get(id).dependsOn());
    }
    assertThat(entries.get(JourneySupport.TC_07).get("depends_on").get(0).asText())
        .isEqualTo(JourneySupport.TC_06);

    // A dependant that runs later is aborted as well, even though its own routes exist.
    assertThatThrownBy(() -> support.requireRoutes(JourneySupport.TC_07, existing))
        .isInstanceOf(TestAbortedException.class)
        .hasMessageContaining("depends on BLOCKED " + JourneySupport.TC_06);

    // A BLOCKED case can never be logged PASS, and nothing in the log is PASS.
    assertThatThrownBy(() -> support.pass(JourneySupport.TC_08))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("never be logged PASS");
    assertThat(read(file).values())
        .allSatisfy(entry -> assertThat(entry.get("outcome").asText()).isEqualTo("BLOCKED"));

    // Cases the missing route does not reach are untouched.
    assertThat(log.isBlocked(JourneySupport.TC_05)).isFalse();
    assertThat(log.isBlocked(JourneySupport.TC_24)).isFalse();
  }

  private Map<String, JsonNode> read(Path file) throws Exception {
    JsonNode array = json.readTree(Files.readString(file, StandardCharsets.UTF_8));
    assertThat(array.isArray()).isTrue();
    Map<String, JsonNode> byCase = new java.util.LinkedHashMap<>();
    array.forEach(entry -> byCase.put(entry.get("case_id").asText(), entry));
    assertThat(byCase).as("one entry per case").hasSize(array.size());
    return byCase;
  }
}
