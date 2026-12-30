package vn.edu.hust.dmhust.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * AC-S3-F21-004-01 to 004-03: SRS version 3 lists every story and AC of the registry once, with the
 * registry's status, shows only {@code implemented} ACs as delivered, and links business rules
 * instead of quoting them.
 */
class SrsV3ConsistencyTest {

  private static final Pattern AC_ROW =
      Pattern.compile(
          "^\\| (AC-S\\d-F\\d{2}-\\d{3}-\\d{2}) \\| .* \\| `(\\w+)` \\| (yes|no) \\| (.*) \\|$");

  private final JsonNode registry;
  private final List<String> srs;

  SrsV3ConsistencyTest() throws Exception {
    registry =
        new ObjectMapper()
            .readTree(Files.readString(RepositoryDocs.resolve("docs/traceability/registry.json")));
    srs = Files.readAllLines(RepositoryDocs.resolve("docs/srs/srs-v3.md"));
  }

  private Map<String, List<String[]>> rows() {
    Map<String, List<String[]>> rows = new HashMap<>();
    for (String line : srs) {
      Matcher m = AC_ROW.matcher(line);
      if (m.matches()) {
        rows.computeIfAbsent(m.group(1), k -> new ArrayList<>())
            .add(new String[] {m.group(2), m.group(3), m.group(4)});
      }
    }
    return rows;
  }

  @Test
  @Tag("AC-S3-F21-004-01")
  void everyStoryAndAcAppearsOnceWithItsRegistryStatus() {
    Map<String, List<String[]>> rows = rows();
    List<String> problems = new ArrayList<>();
    for (JsonNode ac : registry.get("acceptance_criteria")) {
      String id = ac.get("id").asText();
      List<String[]> found = rows.getOrDefault(id, List.of());
      if (found.size() != 1) {
        problems.add(id + " appears " + found.size() + " times");
      } else if (!found.get(0)[0].equals(ac.get("status").asText())) {
        problems.add(id + " shows " + found.get(0)[0] + ", registry " + ac.get("status").asText());
      }
    }
    for (JsonNode story : registry.get("stories")) {
      String heading = "#### " + story.get("id").asText() + " ";
      long count = srs.stream().filter(l -> l.startsWith(heading)).count();
      if (count != 1) {
        problems.add(story.get("id").asText() + " heading appears " + count + " times");
      }
    }
    assertThat(problems).isEmpty();
    assertThat(rows).hasSize(registry.get("acceptance_criteria").size());
  }

  @Test
  @Tag("AC-S3-F21-004-03")
  void onlyImplementedAcsAreShownAsDelivered() {
    rows()
        .forEach((id, found) ->
            found.forEach(row ->
                assertThat(row[1]).as(id).isEqualTo(row[0].equals("implemented") ? "yes" : "no")));
  }

  @Test
  @Tag("AC-S3-F21-004-02")
  void businessRulesAreLinkedByIdNotQuoted() {
    Map<String, List<String[]>> rows = rows();
    for (JsonNode ac : registry.get("acceptance_criteria")) {
      String cell = rows.get(ac.get("id").asText()).get(0)[2];
      for (JsonNode br : ac.get("br_ids")) {
        assertThat(cell).as(ac.get("id").asText()).contains(br.asText());
      }
      assertThat(cell.replaceAll("\\[[^\\]]*\\]\\([^)]*\\)", "").replaceAll("[,\\s—]", ""))
          .as(ac.get("id").asText() + " business-rule cell holds only linked IDs")
          .matches("(BR-[\\w-]+)*");
    }
  }
}
