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
    assertThat(triggers).containsKey("pull_request");
    Map<String, Object> concurrency = (Map<String, Object>) wf.get("concurrency");
    assertThat(concurrency).isNotNull();
    // A newer run for the same pull request cancels the superseded one; other events never cancel.
    assertThat(String.valueOf(concurrency.get("group")))
        .contains("github.event.pull_request.number");
    assertThat(concurrency.get("cancel-in-progress"))
        .isEqualTo("${{ github.event_name == 'pull_request' }}");
  }

  @Test
  @Tag("AC-S1-F01-001-02")
  @SuppressWarnings("unchecked")
  void alsoVerifiesMainAfterEachMergeOnly() throws Exception {
    Map<String, Object> wf = workflow();
    Map<String, Object> triggers =
        (Map<String, Object>) (wf.containsKey("on") ? wf.get("on") : wf.get(true));
    // S3-F19 RF-01: main deploys on every merge, so CI verifies it too, and only main.
    Map<String, Object> push = (Map<String, Object>) triggers.get("push");
    assertThat(push).isNotNull();
    assertThat((List<String>) push.get("branches")).containsExactly("main");
  }

  @Test
  @Tag("AC-S1-F01-001-02")
  void mavenRunsInParallelWithImageSmoke() throws Exception {
    assertThat(job("backend-tests")).doesNotContainKey("needs");
    assertThat(job("verify")).containsEntry("name", "backend-verify");
    assertThat(steps("backend-tests"))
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
  @Tag("AC-S1-F01-001-07")
  @SuppressWarnings("unchecked")
  void ciUsesNoRunArtifacts() throws Exception {
    for (String file : List.of("backend-ci.yml", "frontend-ci.yml")) {
      try (Reader reader = Files.newBufferedReader(WORKFLOW.resolveSibling(file))) {
        Map<String, Object> workflow = new Yaml().load(reader);
        Map<String, Map<String, Object>> jobs =
            (Map<String, Map<String, Object>>) workflow.get("jobs");
        for (Map<String, Object> job : jobs.values()) {
          List<Map<String, Object>> steps = (List<Map<String, Object>>) job.get("steps");
          assertThat(steps)
              .as("%s artifact actions", file)
              .extracting(step -> String.valueOf(step.get("uses")))
              .noneMatch(action ->
                  action.startsWith("actions/upload-artifact@")
                      || action.startsWith("actions/download-artifact@"));
        }
      }
    }
  }

  @Test
  @Tag("AC-S1-F01-001-04")
  @Tag("AC-S1-F01-001-07")
  void applicationJarIsPackagedOnlyOnSuccess() throws Exception {
    List<Map<String, Object>> steps = steps("verify");
    int packaging =
        indexOfRun(
            steps, "./mvnw -B -Dmaven.test.skip=true package", "test -s target/dms-backend-*.jar");
    assertThat(packaging)
        .as("packaging follows strict evidence")
        .isGreaterThan(indexOfRun(steps, "trace.py evidence"));
    assertThat(steps.get(packaging).get("if"))
        .as("packaging uses the default success condition")
        .isNull();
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
  void strictTraceabilityGateRunsAfterTestsAndBeforePackaging() throws Exception {
    // Constitution G8: the gate is `validate --strict` and `evidence --strict`.
    assertThat(job("verify"))
        .containsEntry("needs", List.of("backend-tests", "image-smoke"))
        .containsEntry("if", "${{ !cancelled() }}");
    List<Map<String, Object>> steps = steps("verify");
    List<Map<String, Object>> tests = steps("backend-tests");
    int build = indexOfRun(tests, "./mvnw -B verify");
    assertThat(indexOfRun(tests, "junit_output.py", "$GITHUB_OUTPUT")).isGreaterThan(build);
    int restore =
        indexOfRun(
            steps,
            "MAVEN_RESULT",
            "SUREFIRE_JUNIT:?",
            "FAILSAFE_JUNIT:?",
            "IMAGE_SMOKE_RESULT",
            "exit 1",
            "base64 --decode",
            "target/failsafe-reports/TEST-");
    int validate = indexOfRun(steps, "trace.py validate", "--strict");
    int evidence =
        indexOfRun(
            steps,
            "trace.py evidence",
            "--strict",
            "backend/target/surefire-reports",
            "backend/target/failsafe-reports");
    int jar = indexOfRun(steps, "./mvnw -B -Dmaven.test.skip=true package");
    assertThat(build).as("build step").isGreaterThanOrEqualTo(0);
    assertThat(restore).as("restore both jobs' reports").isGreaterThanOrEqualTo(0);
    assertThat(String.valueOf(steps.get(restore).get("env")))
        .contains(
            "needs.backend-tests.result",
            "needs.image-smoke.result",
            "needs.backend-tests.outputs.surefire",
            "needs.backend-tests.outputs.failsafe",
            "needs.image-smoke.outputs.junit");
    assertThat(validate).as("strict validate step").isGreaterThan(restore);
    assertThat(evidence).as("strict evidence step").isGreaterThan(validate);
    assertThat(jar).as("JAR packaging comes after the gate").isGreaterThan(evidence);
    assertThat(steps.get(validate).get("if")).as("validate runs only after a green build").isNull();
    assertThat(steps.get(evidence).get("if")).as("evidence runs only after a green build").isNull();
  }

  @Test
  @Tag("AC-S1-F01-010-01")
  @Tag("AC-S3-F23-001-02")
  void imageSmokeJobBuildsAndChecksTheImage() throws Exception {
    Map<String, Object> job = job("image-smoke");
    assertThat(job).as("job image-smoke").isNotNull();
    assertThat(job.get("needs")).isNull();
    List<Map<String, Object>> steps = steps("image-smoke");
    String runs = String.join("\n", steps.stream().map(s -> String.valueOf(s.get("run"))).toList());
    assertThat(runs)
        .contains(
            "docker build --build-arg DMS_BUILD_SHA=${{ github.sha }} -t dms-image:${{ github.sha }} .")
        .contains("./mvnw -B -Dit.test=ContainerImageIT")
        .contains("-Ddms.smoke.image=dms-image:${{ github.sha }}")
        // S3-F23: the image reports the commit it was built from, and the smoke test checks it.
        .contains("-Ddms.smoke.commit=${{ github.sha }}")
        .contains("failsafe:integration-test failsafe:verify");
    // The readiness, authentication, non-root and JWT checks live in ContainerImageIT, which
    // supplies its own PostgreSQL container and random signing key, so the JUnit XML is evidence.
    assertThat(steps)
        .anySatisfy(s -> {
          assertThat(String.valueOf(s.get("uses"))).startsWith("aquasecurity/trivy-action");
          assertThat(String.valueOf(s.get("with"))).contains("dms-image:${{ github.sha }}");
        });
    assertThat(job.get("outputs")).isEqualTo(Map.of("junit", "${{ steps.junit.outputs.report }}"));
    assertThat(indexOfRun(steps, "gzip --stdout", "ContainerImageIT.xml", "$GITHUB_OUTPUT"))
        .as("the smoke report is passed after the smoke test")
        .isGreaterThan(indexOfRun(steps, "./mvnw -B -Dit.test=ContainerImageIT"));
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
