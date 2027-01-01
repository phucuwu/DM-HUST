package vn.edu.hust.dmhust.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * AC-S3-F21-003-01: ERD version 3 ({@code docs/design/erd-v3.md}) shows exactly the tables,
 * columns, primary keys, foreign keys and unique columns of a database migrated by every changeset.
 * It also writes the schema to {@code target/erd/schema.json}, from which {@code tools/docs/erd.py}
 * renders the diagrams.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml")
@ActiveProfiles("test")
class ErdV3ConformanceIT {

  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;

  /** table -> column -> "type KEYS" (KEYS from PK, FK, UK in that order). */
  private Map<String, Map<String, String>> schema() {
    Map<String, Map<String, String>> tables = new TreeMap<>();
    jdbc.query(
        """
        SELECT c.table_name, c.column_name, c.udt_name
        FROM information_schema.columns c
        JOIN information_schema.tables t
          ON t.table_schema = c.table_schema AND t.table_name = c.table_name
        WHERE c.table_schema = 'public' AND t.table_type = 'BASE TABLE'
          AND c.table_name NOT IN ('databasechangelog', 'databasechangeloglock')
        """,
        rs -> {
          tables
              .computeIfAbsent(rs.getString(1), k -> new TreeMap<>())
              .put(rs.getString(2), rs.getString(3).replaceFirst("^_", "array_"));
        });
    for (String[] key : new String[][] {{"p", "PK"}, {"f", "FK"}, {"u", "UK"}}) {
      jdbc.query(
          """
          SELECT cl.relname, a.attname
          FROM pg_constraint k
          JOIN pg_class cl ON cl.oid = k.conrelid
          JOIN pg_namespace n ON n.oid = cl.relnamespace AND n.nspname = 'public'
          JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = ANY (k.conkey)
          WHERE k.contype = ?
          """,
          rs -> {
            Map<String, String> columns = tables.get(rs.getString(1));
            if (columns != null) {
              String column = rs.getString(2);
              String current = columns.get(column);
              if (!current.contains(" " + key[1])) {
                columns.put(column, current + " " + key[1]);
              }
            }
          },
          key[0]);
    }
    tables.values().forEach(c -> c.replaceAll((k, v) -> normalize(v)));
    return tables;
  }

  /** "type PK FK UK" in a fixed key order. */
  private static String normalize(String value) {
    String[] parts = value.split(" ");
    StringBuilder out = new StringBuilder(parts[0]);
    for (String key : List.of("PK", "FK", "UK")) {
      for (int i = 1; i < parts.length; i++) {
        if (parts[i].equals(key)) {
          out.append(' ').append(key);
          break;
        }
      }
    }
    return out.toString();
  }

  /** Foreign keys as "child(columns) -> parent". */
  private TreeSet<String> foreignKeys() {
    TreeSet<String> out = new TreeSet<>();
    jdbc.query(
        """
        SELECT child.relname, parent.relname,
               (SELECT string_agg(a.attname, ',' ORDER BY array_position(k.conkey, a.attnum))
                FROM pg_attribute a
                WHERE a.attrelid = k.conrelid AND a.attnum = ANY (k.conkey))
        FROM pg_constraint k
        JOIN pg_class child ON child.oid = k.conrelid
        JOIN pg_class parent ON parent.oid = k.confrelid
        JOIN pg_namespace n ON n.oid = child.relnamespace AND n.nspname = 'public'
        WHERE k.contype = 'f'
        """,
        rs -> {
          out.add(rs.getString(1) + "(" + rs.getString(3) + ") -> " + rs.getString(2));
        });
    return out;
  }

  private static final Pattern ENTITY = Pattern.compile("^\\s{2}(\\w+) \\{$");
  private static final Pattern ATTRIBUTE =
      Pattern.compile(
          "^\\s{4}(\\w+) (\\w+)((?: (?:PK|FK|UK)(?:, ?(?:PK|FK|UK))*)?)(?: \"[^\"]*\")?$");
  private static final Pattern RELATION =
      Pattern.compile("^\\s{2}(\\w+) \\S+ (\\w+) : \"([\\w,]+)\"$");

  @Test
  @Tag("AC-S3-F21-003-01")
  void erdV3ShowsExactlyTheMigratedSchema() throws Exception {
    Map<String, Map<String, String>> database = schema();
    TreeSet<String> databaseKeys = foreignKeys();
    Path target = Path.of("target", "erd", "schema.json");
    Files.createDirectories(target.getParent());
    Files.writeString(
        target,
        json.writerWithDefaultPrettyPrinter()
            .writeValueAsString(Map.of("tables", database, "foreignKeys", databaseKeys)));

    Map<String, Map<String, String>> documented = new TreeMap<>();
    TreeSet<String> documentedKeys = new TreeSet<>();
    List<String> lines = Files.readAllLines(RepositoryDocs.resolve("docs/design/erd-v3.md"));
    boolean inDiagram = false;
    String entity = null;
    for (String line : lines) {
      if (line.startsWith("```mermaid")) {
        inDiagram = true;
        continue;
      }
      if (inDiagram && line.startsWith("```")) {
        inDiagram = false;
        continue;
      }
      if (!inDiagram) {
        continue;
      }
      Matcher m = ENTITY.matcher(line);
      if (m.matches()) {
        entity = m.group(1);
        documented.computeIfAbsent(entity, k -> new TreeMap<>());
        continue;
      }
      if (line.trim().equals("}")) {
        entity = null;
        continue;
      }
      m = ATTRIBUTE.matcher(line);
      if (entity != null && m.matches()) {
        String keys = m.group(3).trim().replace(",", " ");
        documented.get(entity).put(m.group(2), normalize((m.group(1) + " " + keys).trim()));
        continue;
      }
      m = RELATION.matcher(line);
      if (m.matches()) {
        // parent ||--o{ child : "columns"
        documentedKeys.add(m.group(2) + "(" + m.group(3) + ") -> " + m.group(1));
      }
    }

    List<String> differences = new ArrayList<>();
    for (String table : new TreeSet<>(database.keySet())) {
      if (!documented.containsKey(table)) {
        differences.add("missing table " + table);
      } else if (!documented.get(table).equals(database.get(table))) {
        differences.add(
            table + ": database " + database.get(table) + " erd " + documented.get(table));
      }
    }
    documented.keySet().stream()
        .filter(t -> !database.containsKey(t))
        .forEach(t -> differences.add("table not in the database: " + t));
    assertThat(differences).isEmpty();
    assertThat(documentedKeys).isEqualTo(databaseKeys);
    assertThat(database).hasSizeGreaterThanOrEqualTo(69);
  }
}
