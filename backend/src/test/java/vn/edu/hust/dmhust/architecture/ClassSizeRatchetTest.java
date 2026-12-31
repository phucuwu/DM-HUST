package vn.edu.hust.dmhust.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Production classes may not grow past {@value #LIMIT} lines (S3-F19 RF-11). The classes that were
 * already larger are listed in {@code architecture/large-classes.txt} with their size at the time;
 * an entry may be lowered or removed, never raised or added.
 */
class ClassSizeRatchetTest {

  static final int LIMIT = 400;
  private static final Path SOURCES = Path.of("src/main/java");

  @Test
  @Tag("AC-S3-F19-005-01")
  void noProductionClassGrowsPastItsLimit() throws IOException {
    Map<String, Integer> allowed = allowList();
    List<String> violations = new ArrayList<>();
    for (Map.Entry<String, Integer> source : productionSizes().entrySet()) {
      int limit = allowed.getOrDefault(source.getKey(), LIMIT);
      if (source.getValue() > limit) {
        violations.add(source.getKey() + " has " + source.getValue() + " lines; limit " + limit);
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  @Tag("AC-S3-F19-005-01")
  void theAllowListOnlyNamesClassesThatStillNeedIt() throws IOException {
    Map<String, Integer> sizes = productionSizes();
    for (Map.Entry<String, Integer> entry : allowList().entrySet()) {
      assertThat(sizes)
          .as("allow-listed class %s exists", entry.getKey())
          .containsKey(entry.getKey());
      assertThat(entry.getValue())
          .as("allow-list entries are only for classes over %d lines", LIMIT)
          .isGreaterThan(LIMIT);
    }
  }

  /** Lines per production class, keyed by fully qualified name. */
  static Map<String, Integer> productionSizes() throws IOException {
    Map<String, Integer> sizes = new TreeMap<>();
    try (Stream<Path> files = Files.walk(SOURCES)) {
      for (Path file :
          (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
        String name = SOURCES.relativize(file).toString().replace('\\', '/').replace('/', '.');
        name = name.substring(0, name.length() - ".java".length());
        sizes.put(name, Files.readAllLines(file, StandardCharsets.UTF_8).size());
      }
    }
    return sizes;
  }

  static Map<String, Integer> allowList() throws IOException {
    Map<String, Integer> allowed = new TreeMap<>();
    try (InputStream in =
        ClassSizeRatchetTest.class.getResourceAsStream("/architecture/large-classes.txt")) {
      assertThat(in).as("architecture/large-classes.txt on the test classpath").isNotNull();
      for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
        String trimmed = line.strip();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
        String[] parts = trimmed.split("\\s+");
        allowed.put(parts[0], Integer.parseInt(parts[1]));
      }
    }
    return allowed;
  }
}
