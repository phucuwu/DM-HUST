package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Checks the staging deployment configuration (S3-F23): the Heroku deploy workflow and the seed
 * workflow. What happens on Heroku itself is proven by the deploy runs' smoke evidence, not by this
 * test (TRACEABILITY_CONTRACT rule 10).
 */
class StagingDeploymentConfigTest {

  private static final Path WORKFLOWS = Path.of("..", ".github", "workflows");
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
    Map<String, Object> wf = yaml(WORKFLOWS.resolve("heroku-deploy.yml"));
    Map<String, Object> triggers =
        (Map<String, Object>) (wf.containsKey("on") ? wf.get("on") : wf.get(true));
    assertThat((Map<String, Object>) triggers.get("push"))
        .containsEntry("branches", List.of("main"));
    assertThat((Map<String, Object>) wf.get("concurrency"))
        .containsEntry("group", "heroku-production")
        .containsEntry("cancel-in-progress", false);

    List<Map<String, Object>> steps = steps(wf, "deploy");
    int build = indexOf(steps, "--load");
    int scan = indexOf(steps, "aquasecurity/trivy-action");
    int push = indexOf(steps, "push=true");
    int release = indexOf(steps, "/formation");
    int wait = indexOf(steps, "/version.json");
    int smoke = indexOf(steps, "deploy/staging/smoke.sh");
    assertThat(List.of(build, scan, push, release, wait, smoke)).doesNotContain(-1);
    assertThat(build).isLessThan(scan);
    assertThat(scan).as("nothing is pushed before the scan passes").isLessThan(push);
    assertThat(push).isLessThan(release);
    assertThat(release).isLessThan(wait);
    assertThat(wait).isLessThan(smoke);
    for (int step : List.of(build, push)) {
      assertThat(String.valueOf(steps.get(step).get("run")))
          .as("the scanned build and the pushed build take the same arguments")
          .contains("--platform linux/amd64 --provenance=false")
          .contains("--build-arg \"DMS_BUILD_SHA=$GITHUB_SHA\"");
    }

    Map<String, Object> trivy = (Map<String, Object>) steps.get(scan).get("with");
    assertThat(trivy)
        .containsEntry("severity", "CRITICAL,HIGH")
        .containsEntry("ignore-unfixed", true)
        .containsEntry("exit-code", "1");
    assertThat(String.valueOf(steps.get(release).get("run")))
        .as("the release step re-checks the tip of main")
        .contains("branches/main")
        .contains("superseded");

    int rollback = indexOf(steps, "{release:$release}");
    assertThat(rollback).as("a failed release is rolled back").isGreaterThan(smoke);
    assertThat(String.valueOf(steps.get(rollback).get("if")))
        .contains("failure()")
        .contains("steps.release.outputs.previous != ''");
  }

  @Test
  @Tag("AC-S3-F23-001-05")
  @Tag("AC-S3-F23-003-05")
  void workflowsHoldNoSecretValue() throws Exception {
    String deploy = Files.readString(WORKFLOWS.resolve("heroku-deploy.yml"));
    String seed = Files.readString(WORKFLOWS.resolve("staging-seed.yml"));
    // The only secrets are references by name, passed through the environment.
    assertThat(SECRET_REFERENCE.matcher(deploy).results().count()).isPositive();
    assertThat(deploy).doesNotContain("set -x").doesNotContain("echo \"$HEROKU_API_KEY");
    assertThat(deploy.replace("${{ secrets.HEROKU_API_KEY }}", ""))
        .as("the deploy reads one secret only")
        .doesNotContain("secrets.");
    assertThat(seed).doesNotContain("set -x").contains("secrets.STAGING_DEMO_STUDENT_PASSWORD");
  }

  @Test
  @Tag("AC-S3-F23-001-04")
  @SuppressWarnings("unchecked")
  void deployAndSeedUseTheSameHttpsOrigin() throws Exception {
    Map<String, Object> deploy =
        (Map<String, Object>)
            ((Map<String, Object>) yaml(WORKFLOWS.resolve("heroku-deploy.yml")).get("jobs"))
                .get("deploy");
    Map<String, Object> seed =
        (Map<String, Object>)
            ((Map<String, Object>) yaml(WORKFLOWS.resolve("staging-seed.yml")).get("jobs"))
                .get("seed");
    String origin = String.valueOf(((Map<String, Object>) deploy.get("env")).get("APP_URL"));
    assertThat(origin).startsWith("https://").doesNotEndWith("/");
    assertThat((Map<String, Object>) seed.get("env")).containsEntry("STAGING_URL", origin);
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
