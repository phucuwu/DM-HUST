package vn.edu.hust.dmhust.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * AC-S3-F21-007-01: {@code docs/technical/configuration.md} lists every environment variable the
 * application, its example files and the local database read, lists none that nothing reads, and
 * shows no default for a secret.
 */
class ConfigurationReferenceTest {

  private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Z][A-Z0-9_]*)");
  private static final Pattern LITERAL =
      Pattern.compile("\"((?:DMS|DATABASE)_[A-Z0-9_]*[A-Z0-9])\"");
  private static final Pattern ENV_LINE = Pattern.compile("^([A-Z][A-Z0-9_]*)=", Pattern.MULTILINE);
  private static final Pattern ROW =
      Pattern.compile("^\\| (`[A-Z][A-Z0-9_]*`(?:, `[A-Z][A-Z0-9_]*`)*) \\|(.*)$");
  private static final Pattern NAME = Pattern.compile("`([A-Z][A-Z0-9_]*)`");

  /** Every variable name read by the code, the configuration or an example file. */
  private static Set<String> read() throws IOException {
    Set<String> names = new TreeSet<>();
    Path backend = RepositoryDocs.resolve("backend");
    try (Stream<Path> files = Files.walk(backend.resolve("src/main"))) {
      for (Path f : files.filter(Files::isRegularFile).toList()) {
        String name = f.getFileName().toString();
        if (!(name.endsWith(".java") || name.endsWith(".yml") || name.endsWith(".properties"))) {
          continue;
        }
        String text = Files.readString(f);
        collect(PLACEHOLDER.matcher(text), names);
        if (name.endsWith(".java")) {
          collect(LITERAL.matcher(text), names);
        }
      }
    }
    collect(ENV_LINE.matcher(Files.readString(backend.resolve(".env.example"))), names);
    collect(
        ENV_LINE.matcher(Files.readString(RepositoryDocs.resolve("frontend/.env.example"))), names);
    return names;
  }

  private static void collect(Matcher m, Set<String> out) {
    while (m.find()) {
      out.add(m.group(1));
    }
  }

  private record Row(List<String> names, List<String> cells) {}

  private static List<Row> rows() throws IOException {
    List<Row> rows = new ArrayList<>();
    for (String line :
        Files.readAllLines(RepositoryDocs.resolve("docs/technical/configuration.md"))) {
      Matcher m = ROW.matcher(line);
      if (!m.matches()) {
        continue;
      }
      List<String> names = new ArrayList<>();
      Matcher n = NAME.matcher(m.group(1));
      while (n.find()) {
        names.add(n.group(1));
      }
      List<String> cells = new ArrayList<>();
      for (String cell : m.group(2).split("\\|")) {
        cells.add(cell.trim());
      }
      rows.add(new Row(names, cells));
    }
    return rows;
  }

  @Test
  @Tag("AC-S3-F21-007-01")
  void everyVariableReadIsDocumentedAndNoDocumentedVariableIsUnread() throws IOException {
    Set<String> read = read();
    Set<String> documented = new TreeSet<>();
    rows().forEach(r -> documented.addAll(r.names()));
    // A name read as a prefix (the seed accounts build "<prefix>_EMAIL" and so on) is documented
    // when its suffixed names are.
    List<String> undocumented =
        read.stream()
            .filter(n -> !documented.contains(n))
            .filter(n -> documented.stream().noneMatch(d -> d.startsWith(n + "_")))
            .toList();
    assertThat(undocumented).as("read but not in configuration.md").isEmpty();
    List<String> unread =
        documented.stream()
            .filter(d -> !read.contains(d))
            .filter(d -> read.stream().noneMatch(n -> d.startsWith(n + "_")))
            .toList();
    assertThat(unread).as("in configuration.md but read by nothing").isEmpty();
  }

  @Test
  @Tag("AC-S3-F21-007-01")
  void noSecretHasADefault() throws IOException {
    for (Row row : rows()) {
      if (row.cells().size() >= 4 && row.cells().get(3).equals("yes")) {
        assertThat(row.cells().get(2)).as(row.names() + " default").isIn("—", "", "empty");
      }
    }
  }
}
