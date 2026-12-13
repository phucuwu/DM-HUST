package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * S1-F03 T008: the SQL of the student module names only the relations it may read: its own {@code
 * student}, {@code profile_correction_request} and, since S2-F12 slice S9, {@code
 * profile_evidence_file}, identity's published view {@code account_directory}
 * (10-approval-record.md K-2; research R2) and {@code audit_event}. Any other identity relation,
 * such as {@code user_account}, fails the build.
 */
class StudentSqlWhitelistTest {

  static final Set<String> ALLOWED =
      Set.of(
          "student",
          "profile_correction_request",
          "profile_evidence_file",
          "account_directory",
          "audit_event");

  private static final Path SOURCES =
      Path.of("src", "main", "java", "vn", "edu", "hust", "dmhust", "modules", "student");
  private static final Pattern STRING = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
  private static final Pattern RELATION =
      Pattern.compile(
          "\\b(?:FROM|JOIN|INTO|(?<!FOR )(?<!FOR SHARE )UPDATE)\\s+([a-z_][a-z0-9_]*)",
          Pattern.CASE_INSENSITIVE);

  /** The relations named by the SQL-looking string literals of {@code source}. */
  static Set<String> relations(String source) {
    Set<String> found = new TreeSet<>();
    StringBuilder sql = new StringBuilder();
    Matcher strings = STRING.matcher(source);
    while (strings.find()) {
      sql.append(strings.group(1)).append(' ');
    }
    Matcher m = RELATION.matcher(sql);
    while (m.find()) {
      String name = m.group(1).toLowerCase(Locale.ROOT);
      if (!Set.of("select", "update", "share", "the").contains(name)) {
        found.add(name);
      }
    }
    return found;
  }

  @Test
  void theStudentModuleReadsOnlyItsAllowedRelations() throws IOException {
    List<String> violations = new ArrayList<>();
    try (Stream<Path> files = Files.walk(SOURCES)) {
      for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
        for (String relation : relations(Files.readString(file))) {
          if (!ALLOWED.contains(relation)) {
            violations.add(file.getFileName() + ": " + relation);
          }
        }
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void theScanFindsTheRelationsTheModuleUses() throws IOException {
    String directory =
        Files.readString(
            SOURCES.resolve(
                "infrastructure/persistence/adapter/StudentReadRepositoryAdapter.java"));
    assertThat(relations(directory)).contains("student", "account_directory");
  }

  @Test
  void theCheckRejectsAnIdentityTable() {
    String fixture =
        "jdbc.query(\"SELECT s.* FROM student s JOIN user_account a ON a.id = s.account_id\");"
            + " jdbc.update(\"UPDATE dms_session SET revoked_at = now()\");"
            + " jdbc.query(\"SELECT 1 FROM student WHERE account_id = :id FOR UPDATE\");";
    assertThat(relations(fixture))
        .containsExactlyInAnyOrder("student", "user_account", "dms_session");
  }
}
