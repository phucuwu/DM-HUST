package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Checks the staging deployment configuration (S3-F23): the deploy and seed workflows and the
 * Render Blueprint. What happens on Render itself is proven by the deploy runs' smoke evidence, not
 * by this test (TRACEABILITY_CONTRACT rule 10).
 */
class StagingDeploymentConfigTest {

  private static final Path WORKFLOWS = Path.of("..", ".github", "workflows");
  private static final Path BLUEPRINT = Path.of("..", "render.yaml");
  private static final Pattern SECRET_REFERENCE = Pattern.compile("\\$\\{\\{\\s*secrets\\.");

  @SuppressWarnings("unchecked")
  private static Map<String, Object> yaml(Path file) throws Exception {
    try (Reader reader = Files.newBufferedReader(file)) {
      return new Yaml().load(reader);
    }
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> steps(Map<String, Object> workflow, String job) {
    Map<String, Object> jobs = (Map<String, Object>) workflow.get("jobs");
    return (List<Map<String, Object>>) ((Map<String, Object>) jobs.get(job)).get("steps");
  }

  private static int indexOf(List<Map<String, Object>> steps, String fragment) {
    for (int i = 0; i < steps.size(); i++) {
      Map<String, Object> step = steps.get(i);
      if (String.valueOf(step.get("run")).contains(fragment)
          || String.valueOf(step.get("uses")).contains(fragment)) {
        return i;
      }
    }
    return -1;
  }

  @Test
  @Tag("AC-S3-F23-001-01")
  @Tag("AC-S3-F23-001-03")
  @SuppressWarnings("unchecked")
  void deployWorkflowReleasesOnlyTheScannedTipOfMainAndChecksIt() throws Exception {
    Map<String, Object> wf = yaml(WORKFLOWS.resolve("staging-deploy.yml"));
    Map<String, Object> triggers =
        (Map<String, Object>) (wf.containsKey("on") ? wf.get("on") : wf.get(true));
    assertThat((Map<String, Object>) triggers.get("push"))
        .containsEntry("branches", List.of("main"));
    assertThat((Map<String, Object>) wf.get("concurrency"))
        .containsEntry("group", "staging")
        .containsEntry("cancel-in-progress", false);

    List<Map<String, Object>> steps = steps(wf, "deploy");
    int build = indexOf(steps, "--build-arg \"DMS_BUILD_SHA=$GITHUB_SHA\"");
    int scan = indexOf(steps, "aquasecurity/trivy-action");
    int push = indexOf(steps, "docker push");
    int release = indexOf(steps, "imgURL=");
    int wait = indexOf(steps, "/version.json");
    int smoke = indexOf(steps, "deploy/render/smoke.sh");
    assertThat(List.of(build, scan, push, release, wait, smoke)).doesNotContain(-1);
    assertThat(build).isLessThan(scan);
    assertThat(scan).as("only a scanned image is pushed").isLessThan(push);
    assertThat(push).isLessThan(release);
    assertThat(release).isLessThan(wait);
    assertThat(wait).isLessThan(smoke);

    Map<String, Object> trivy = (Map<String, Object>) steps.get(scan).get("with");
    assertThat(trivy)
        .containsEntry("severity", "CRITICAL,HIGH")
        .containsEntry("ignore-unfixed", true)
        .containsEntry("exit-code", "1");
    assertThat(String.valueOf(steps.get(release).get("run")))
        .as("the release step re-checks the tip of main")
        .contains("branches/main")
        .contains("superseded");
  }

  @Test
  @Tag("AC-S3-F23-001-05")
  @Tag("AC-S3-F23-003-05")
  void workflowsAndBlueprintHoldNoSecretValue() throws Exception {
    String deploy = Files.readString(WORKFLOWS.resolve("staging-deploy.yml"));
    String seed = Files.readString(WORKFLOWS.resolve("staging-seed.yml"));
    // The only secrets are references by name, passed through the environment.
    assertThat(SECRET_REFERENCE.matcher(deploy).results().count()).isPositive();
    assertThat(deploy).doesNotContain("set -x").doesNotContain("echo \"$DEPLOY_HOOK");
    assertThat(seed).doesNotContain("set -x").contains("secrets.STAGING_DEMO_STUDENT_PASSWORD");

    Map<String, Object> blueprint = yaml(BLUEPRINT);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> services = (List<Map<String, Object>>) blueprint.get("services");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> vars = (List<Map<String, Object>>) services.get(0).get("envVars");
    List<String> secretNames =
        Stream.of(
                "DB_USERNAME",
                "DB_PASSWORD",
                "DMS_JWT_SIGNING_KEY",
                "DMS_RATE_LIMIT_KEY",
                "DMS_BOOTSTRAP_ADMIN_PASSWORD",
                "DMS_SEED_HOUSING_MANAGER_PASSWORD",
                "DMS_SEED_ACCOMMODATION_STAFF_PASSWORD",
                "DMS_MAIL_PASSWORD",
                "DMS_GOOGLE_CLIENT_SECRET")
            .toList();
    for (String name : secretNames) {
      assertThat(vars)
          .as(name + " is asked for in the dashboard, never valued in Git")
          .anySatisfy(v -> {
            assertThat(v.get("key")).isEqualTo(name);
            assertThat(v).containsEntry("sync", false).doesNotContainKey("value");
          });
    }
    assertThat(vars)
        .as("Neon's URL breaks the DATABASE_URL parser")
        .noneSatisfy(v -> assertThat(v.get("key")).isEqualTo("DATABASE_URL"));
  }

  @Test
  @Tag("AC-S3-F23-001-04")
  @SuppressWarnings("unchecked")
  void blueprintRunsTheSharedDevProfileBehindTheReadinessHealthCheck() throws Exception {
    Map<String, Object> service =
        ((List<Map<String, Object>>) yaml(BLUEPRINT).get("services")).get(0);
    assertThat(service)
        .containsEntry("runtime", "image")
        .containsEntry("healthCheckPath", "/actuator/health/readiness")
        .containsEntry("numInstances", 1);
    List<Map<String, Object>> vars = (List<Map<String, Object>>) service.get("envVars");
    assertThat(vars)
        .anySatisfy(v ->
            assertThat(v)
                .containsEntry("key", "SPRING_PROFILES_ACTIVE")
                .containsEntry("value", "shared-dev"));
    // The allowed origin is the staging origin, typed by the operator; never a wildcard and never
    // a cookie downgrade.
    assertThat(vars)
        .anySatisfy(v ->
            assertThat(v)
                .containsEntry("key", "DMS_CORS_ALLOWED_ORIGINS")
                .containsEntry("sync", false));
    assertThat(vars)
        .noneSatisfy(v -> assertThat(v.get("key")).isIn("DMS_COOKIE_SECURE", "DMS_COOKIE_DOMAIN"));
  }

  @Test
  @Tag("AC-S3-F23-003-04")
  @SuppressWarnings("unchecked")
  void seedWorkflowIsManualAndTargetsOnlyTheStagingUrl() throws Exception {
    Map<String, Object> wf = yaml(WORKFLOWS.resolve("staging-seed.yml"));
    Map<String, Object> triggers =
        (Map<String, Object>) (wf.containsKey("on") ? wf.get("on") : wf.get(true));
    assertThat(triggers).containsOnlyKeys("workflow_dispatch");
    List<Map<String, Object>> steps = steps(wf, "seed");
    String run = String.valueOf(steps.get(indexOf(steps, "seed_staging.py")).get("run"));
    assertThat(run).contains("--base-url \"$STAGING_URL\" --expect-url \"$STAGING_URL\"");
    assertThat(indexOf(steps, "unittest discover"))
        .as("the script's own tests run before it touches staging")
        .isBetween(0, indexOf(steps, "seed_staging.py") - 1);
  }
}
