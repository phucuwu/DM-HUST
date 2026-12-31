package vn.edu.hust.dmhust.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * AC-S3-F21-007-02: every relative link and {@code #anchor} in the documentation under {@code
 * docs/} (except {@code docs/traceability/}) resolves to an existing file and heading.
 */
class DocumentationLinksTest {

  private static final Pattern LINK = Pattern.compile("\\[[^\\]]*\\]\\(([^)\\s]+)\\)");
  private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.*?)\\s*#*\\s*$");

  private final Map<Path, Set<String>> anchors = new HashMap<>();

  /** GitHub's heading anchor: lower case, punctuation removed, spaces to hyphens. */
  static String slug(String heading) {
    String text = heading.replaceAll("`", "").replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1");
    return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}\\s_-]", "").replace(' ', '-');
  }

  private Set<String> anchorsOf(Path file) throws IOException {
    Set<String> cached = anchors.get(file);
    if (cached != null) {
      return cached;
    }
    Set<String> out = new HashSet<>();
    Map<String, Integer> seen = new HashMap<>();
    boolean fence = false;
    for (String line : Files.readAllLines(file)) {
      if (line.startsWith("```")) {
        fence = !fence;
        continue;
      }
      Matcher m = HEADING.matcher(line);
      if (!fence && m.matches()) {
        String s = slug(m.group(1));
        int n = seen.merge(s, 1, Integer::sum);
        out.add(n == 1 ? s : s + "-" + (n - 1));
      }
    }
    anchors.put(file, out);
    return out;
  }

  @Test
  @Tag("AC-S3-F21-007-02")
  void everyRelativeLinkAndAnchorResolves() throws IOException {
    Path docs = RepositoryDocs.resolve("docs");
    List<String> broken = new ArrayList<>();
    int checked = 0;
    List<Path> files;
    try (Stream<Path> walk = Files.walk(docs)) {
      files =
          walk.filter(p -> p.toString().endsWith(".md"))
              .filter(p -> !docs.relativize(p).startsWith("traceability"))
              .toList();
    }
    for (Path file : files) {
      boolean fence = false;
      for (String line : Files.readAllLines(file)) {
        if (line.startsWith("```")) {
          fence = !fence;
          continue;
        }
        if (fence) {
          continue;
        }
        Matcher m = LINK.matcher(line);
        while (m.find()) {
          String target = m.group(1);
          if (target.matches("^[a-z]+:.*")) {
            continue; // http, https, mailto
          }
          checked++;
          String anchor = null;
          int hash = target.indexOf('#');
          if (hash >= 0) {
            anchor = target.substring(hash + 1);
            target = target.substring(0, hash);
          }
          Path resolved =
              target.isEmpty()
                  ? file
                  : file.getParent()
                      .resolve(URLDecoder.decode(target, StandardCharsets.UTF_8))
                      .normalize();
          String where = docs.getParent().relativize(file) + ": " + m.group(1);
          if (!Files.exists(resolved)) {
            broken.add(where + " (no such file)");
          } else if (anchor != null
              && resolved.toString().endsWith(".md")
              && !anchorsOf(resolved).contains(anchor)) {
            broken.add(where + " (no such heading)");
          }
        }
      }
    }
    assertThat(checked).isPositive();
    assertThat(broken).isEmpty();
  }

  @Test
  @Tag("AC-S3-F21-007-02")
  void slugsFollowGitHub() {
    assertThat(slug("12 Invariants enforced only by the application"))
        .isEqualTo("12-invariants-enforced-only-by-the-application");
    assertThat(slug("Finance routes (opt-in)")).isEqualTo("finance-routes-opt-in");
    assertThat(slug("Module `finance` (24 tables)")).isEqualTo("module-finance-24-tables");
  }
}
