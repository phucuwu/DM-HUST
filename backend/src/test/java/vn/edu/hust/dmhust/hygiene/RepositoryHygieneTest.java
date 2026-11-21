package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** AC-S1-F01-009-03: no secret is committed or defaulted; Hibernate only validates the schema. */
class RepositoryHygieneTest {

  /** A variable whose name contains one of these words is a secret. */
  private static final Pattern SECRET_NAME = Pattern.compile("PASSWORD|SECRET|KEY|TOKEN|USER");

  private static final Path BACKEND = Path.of("").toAbsolutePath();

  @Test
  @Tag("AC-S1-F01-009-03")
  void noEnvFileIsTracked() throws Exception {
    Process git =
        new ProcessBuilder("git", "ls-files").directory(BACKEND.getParent().toFile()).start();
    List<String> files =
        new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
    assertThat(git.waitFor()).isZero();
    assertThat(files).isNotEmpty();
    assertThat(files)
        .noneMatch(f ->
            f.equals(".env") || f.endsWith("/.env") || f.matches(".*/\\.env\\.(?!example$).*"));
  }

  @Test
  @Tag("AC-S1-F01-009-03")
  void envExampleHoldsOnlyPlaceholdersForSecrets() throws Exception {
    List<String> lines = Files.readAllLines(BACKEND.resolve(".env.example"));
    assertThat(lines).isNotEmpty();
    for (String line : lines) {
      String trimmed = line.trim();
      if (trimmed.isEmpty() || trimmed.startsWith("#")) {
        continue;
      }
      int eq = trimmed.indexOf('=');
      assertThat(eq).as("malformed line: %s", line).isPositive();
      String name = trimmed.substring(0, eq);
      String value = trimmed.substring(eq + 1).trim();
      if (SECRET_NAME.matcher(name).find()) {
        assertThat(value.isEmpty() || value.matches("<[^>]*>"))
            .as("%s must be empty or a <placeholder>, was '%s'", name, value)
            .isTrue();
      }
    }
  }

  @Test
  @Tag("AC-S1-F01-009-03")
  void noConfigurationFileGivesASecretADefault() throws Exception {
    Pattern defaulted = Pattern.compile("\\$\\{([A-Z0-9_]+):");
    for (Path file : applicationYamlFiles()) {
      Matcher m = defaulted.matcher(Files.readString(file));
      while (m.find()) {
        assertThat(SECRET_NAME.matcher(m.group(1)).find())
            .as("%s gives secret %s a default", file.getFileName(), m.group(1))
            .isFalse();
      }
    }
  }

  @Test
  @Tag("AC-S1-F01-009-03")
  @Tag("AC-S1-F01-007-04")
  void hibernateOnlyEverValidatesTheSchema() throws Exception {
    Pattern ddl = Pattern.compile("ddl-auto:\\s*([\\w-]+)");
    boolean sawValidate = false;
    for (Path file : applicationYamlFiles()) {
      Matcher m = ddl.matcher(Files.readString(file));
      while (m.find()) {
        assertThat(m.group(1)).as("ddl-auto in %s", file.getFileName()).isEqualTo("validate");
        sawValidate = true;
      }
    }
    assertThat(sawValidate).as("application.yml must set ddl-auto: validate").isTrue();
  }

  private static List<Path> applicationYamlFiles() throws IOException {
    try (Stream<Path> paths = Files.walk(BACKEND.resolve("src"))) {
      List<Path> files =
          paths.filter(p -> p.getFileName().toString().matches("application.*\\.ya?ml")).toList();
      assertThat(files).isNotEmpty();
      return files;
    }
  }
}
