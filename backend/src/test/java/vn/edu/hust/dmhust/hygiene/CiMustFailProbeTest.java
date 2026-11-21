package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * DO NOT MERGE. Throwaway proof for task T018 (AC-S1-F01-001-04): a pull request containing this
 * deliberately failing test must make the CI {@code verify} job fail, name this test, and upload no
 * {@code app-} artifact. Record the run URL, then close the pull request and delete the branch
 * {@code test/s1-f01-ci-must-fail}.
 */
class CiMustFailProbeTest {

  @Test
  @Tag("AC-S1-F01-001-04")
  void deliberatelyFailingTestMustFailTheCiRun() {
    assertThat(false).as("deliberate failure for T018; this branch must never be merged").isTrue();
  }
}
