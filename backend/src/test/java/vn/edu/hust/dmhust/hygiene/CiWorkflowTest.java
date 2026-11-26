package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Checks the CI workflow configuration. The behavior itself (a failing test fails the run; a
 * missing Docker fails the build) is proven by real CI runs recorded as delivery evidence (analysis
 * C3).
 */
class CiWorkflowTest {

  private static final Path WORKFLOW = Path.of("..", ".github", "workflows", "backend-ci.yml");

  @SuppressWarnings("unchecked")
  private static Map<String, Object> workflow() throws Exception {
    try (Reader reader = Files.newBufferedReader(WORKFLOW)) {
      return new Yaml().load(reader);
    }
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> job(String name) throws Exception {
    return (Map<String, Object>) ((Map<String, Object>) workflow().get("jobs")).get(name);
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> steps(String job) throws Exception {
    return (List<Map<String, Object>>) job(job).get("steps");
  }

  @Test
  @Tag("AC-S1-F01-001-02")
  @SuppressWarnings("unchecked")
  void runsOnPullRequestsWithConcurrencyCancellation() throws Exception {
    Map<String, Object> wf = workflow();
    // YAML 1.1 reads the key "on" as boolean true.
    Map<String, Object> triggers =
        (Map<String, Object>) (wf.containsKey("on") ? wf.get("on") : wf.get(true));
    assertThat(triggers).containsKey("pull_request").doesNotContainKey("push");
    Map<String, Object> concurrency = (Map<String, Object>) wf.get("concurrency");
    assertThat(concurrency).isNotNull().containsEntry("cancel-in-progress", true);
  }

  @Test
  @Tag("AC-S1-F01-001-02")
  void verifyJobRunsTheFullBuild() throws Exception {
    assertThat(steps("verify"))
        .anySatisfy(s -> assertThat(String.valueOf(s.get("run"))).contains("./mvnw -B verify"));
  }

  @Test
  @Tag("AC-S1-F01-001-02")
  void noStepIsAllowedToFailSilently() throws Exception {
    @SuppressWarnings("unchecked")
    Map<String, Object> jobs = (Map<String, Object>) workflow().get("jobs");
    for (String name : jobs.keySet()) {
      assertThat(steps(name))
          .noneSatisfy(s -> assertThat(s.get("continue-on-error")).isEqualTo(true));
    }
  }

  @Test
  @Tag("AC-S1-F01-001-04")
  @Tag("AC-S1-F01-001-06")
  void junitReportsAreAlwaysKeptAndNamedWithTheCommit() throws Exception {
    assertThat(steps("verify"))
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("uses"))).startsWith("actions/upload-artifact");
          assertThat(String.valueOf(s.get("if"))).isEqualTo("always()");
          assertThat(String.valueOf(s.get("with"))).contains("junit-${{ github.sha }}");
        });
  }

  @Test
  @Tag("AC-S1-F01-001-04")
  @Tag("AC-S1-F01-001-06")
  void applicationJarIsKeptOnlyOnSuccess() throws Exception {
    // The JAR is published by the final evidence job, not by the test job.
    assertThat(steps("verify"))
        .noneSatisfy(
            s -> assertThat(String.valueOf(s.get("with"))).contains("app-${{ github.sha }}"));
    assertThat(steps("evidence"))
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("uses"))).startsWith("actions/upload-artifact");
          assertThat(String.valueOf(s.get("with"))).contains("app-${{ github.sha }}");
          assertThat(String.valueOf(s.get("if"))).isEqualTo("success()");
        });
  }

  private static int indexOfRun(List<Map<String, Object>> steps, String... fragments) {
    for (int i = 0; i < steps.size(); i++) {
      String run = String.valueOf(steps.get(i).get("run"));
      if (List.of(fragments).stream().allMatch(run::contains)) {
        return i;
      }
    }
    return -1;
  }

  @Test
  @Tag("AC-S1-F01-001-02")
  @SuppressWarnings("unchecked")
  void strictTraceabilityGateRunsAfterTestsAndBeforeTheJarIsKept() throws Exception {
    // Constitution G8: the gate is `validate --strict` and `evidence --strict`.
    assertThat(indexOfRun(steps("verify"), "./mvnw -B verify"))
        .as("build step")
        .isGreaterThanOrEqualTo(0);
    assertThat((List<Object>) job("evidence").get("needs"))
        .as("the gate waits for both test jobs")
        .contains("verify", "image-smoke");

    List<Map<String, Object>> steps = steps("evidence");
    int validate = indexOfRun(steps, "trace.py validate", "--strict");
    int evidence =
        indexOfRun(
            steps,
            "trace.py evidence",
            "--strict",
            "backend/target/surefire-reports",
            "backend/target/failsafe-reports",
            "backend/target/image-reports");
    int jar = -1;
    for (int i = 0; i < steps.size(); i++) {
      if (String.valueOf(steps.get(i).get("with")).contains("app-${{ github.sha }}")) {
        jar = i;
      }
    }
    assertThat(validate).as("strict validate step").isGreaterThanOrEqualTo(0);
    assertThat(evidence).as("strict evidence step").isGreaterThan(validate);
    assertThat(jar)
        .as("JAR upload comes after the gate")
        .isGreaterThan(Math.max(validate, evidence));
    assertThat(steps.get(validate).get("if")).as("validate runs only after a green build").isNull();
    assertThat(steps.get(evidence).get("if")).as("evidence runs only after a green build").isNull();
  }

  @Test
  @Tag("AC-S1-F01-010-01")
  void imageSmokeJobBuildsAndChecksTheImageInParallel() throws Exception {
    Map<String, Object> job = job("image-smoke");
    assertThat(job).as("job image-smoke").isNotNull();
    assertThat(job.get("needs")).isNull();
    List<Map<String, Object>> steps = steps("image-smoke");
    String runs = String.join("\n", steps.stream().map(s -> String.valueOf(s.get("run"))).toList());
    assertThat(runs)
        .contains("docker build -t dms-railway:${{ github.sha }} .")
        .contains("./mvnw -B -Dit.test=ContainerImageIT")
        .contains("-Ddms.smoke.image=dms-railway:${{ github.sha }}")
        .contains("failsafe:integration-test failsafe:verify");
    // The readiness, authentication, non-root and JWT checks live in ContainerImageIT, which
    // supplies its own PostgreSQL container and random signing key, so the JUnit XML is evidence.
    assertThat(steps)
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("uses"))).startsWith("aquasecurity/trivy-action");
          assertThat(String.valueOf(s.get("with"))).contains("dms-railway:${{ github.sha }}");
        });
    assertThat(steps)
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("uses"))).startsWith("actions/upload-artifact");
          assertThat(String.valueOf(s.get("if"))).isEqualTo("always()");
          assertThat(String.valueOf(s.get("with"))).contains("image-junit-${{ github.sha }}");
          assertThat(String.valueOf(s.get("with"))).contains("TEST-*ContainerImageIT.xml");
        });
  }

  @Test
  @Tag("AC-S1-F01-001-05")
  void integrationTestsMustFailWithoutDocker() throws Exception {
    // DOCKER_HOST alone does not disable Docker (Testcontainers falls back to the default socket),
    // so the daemon must be stopped and its absence checked before the tests run.
    assertThat(steps("docker-unavailable"))
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("run"))).contains("systemctl stop docker");
          assertThat(String.valueOf(s.get("run"))).contains("docker info");
        });
    assertThat(steps("docker-unavailable"))
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("env"))).contains("DOCKER_HOST");
          assertThat(String.valueOf(s.get("run"))).contains("failsafe:integration-test");
        });
  }
}
