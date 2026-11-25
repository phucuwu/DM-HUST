package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The {@code audit_event} table matches data-model.md exactly: columns, types, lengths,
 * nullability, primary key, the two indexes and the CHECK constraints.
 */
class AuditSchemaIT extends PostgresIT {

  /** column → "type length nullable", in data-model.md order. */
  private static final Map<String, String> EXPECTED = new LinkedHashMap<>();

  static {
    EXPECTED.put("id", "uuid - NO");
    EXPECTED.put("occurred_at", "timestamp with time zone - NO");
    EXPECTED.put("actor_type", "character varying 20 NO");
    EXPECTED.put("actor_account_id", "uuid - YES");
    EXPECTED.put("event_type", "character varying 100 NO");
    EXPECTED.put("target_type", "character varying 50 NO");
    EXPECTED.put("target_id", "character varying 100 NO");
    EXPECTED.put("outcome", "character varying 20 NO");
    EXPECTED.put("reason", "text - YES");
    EXPECTED.put("old_values", "jsonb - YES");
    EXPECTED.put("new_values", "jsonb - YES");
  }

  @Autowired JdbcTemplate jdbc;

  @Test
  @Tag("AC-S1-F01-005-01")
  void columnsMatchTheDataModel() {
    Map<String, String> actual = new LinkedHashMap<>();
    jdbc.query(
        "SELECT column_name, data_type, character_maximum_length, is_nullable"
            + " FROM information_schema.columns WHERE table_name = 'audit_event'"
            + " ORDER BY ordinal_position",
        rs -> {
          Object length = rs.getObject("character_maximum_length");
          actual.put(
              rs.getString("column_name"),
              rs.getString("data_type")
                  + " "
                  + (length == null ? "-" : length)
                  + " "
                  + rs.getString("is_nullable"));
        });
    assertThat(actual).containsExactlyEntriesOf(EXPECTED);

    assertThat(
            jdbc.queryForList(
                "SELECT a.attname FROM pg_index i JOIN pg_attribute a"
                    + " ON a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey)"
                    + " WHERE i.indrelid = 'audit_event'::regclass AND i.indisprimary",
                String.class))
        .containsExactly("id");
  }

  @Test
  @Tag("AC-S1-F01-005-01")
  void indexesExistWithTheirColumnOrder() {
    List<String> definitions =
        jdbc.queryForList(
            "SELECT indexdef FROM pg_indexes WHERE tablename = 'audit_event'"
                + " AND indexname <> 'pk_audit_event'",
            String.class);
    assertThat(definitions)
        .hasSize(3)
        .anyMatch(d -> d.endsWith("(target_type, target_id, occurred_at)"))
        .anyMatch(d -> d.endsWith("(target_type, target_id, event_type, outcome, occurred_at)"))
        .anyMatch(d -> d.endsWith("(actor_account_id, occurred_at)"));
  }

  @Test
  @Tag("AC-S1-F01-005-03")
  void theChecksEnforceTheAllowedValuesAndTheActorRule() throws Exception {
    assertThat(
            jdbc.queryForList(
                "SELECT conname FROM pg_constraint WHERE conrelid = 'audit_event'::regclass"
                    + " AND contype = 'c' ORDER BY conname",
                String.class))
        .containsExactly(
            "ck_audit_event_actor_account", "ck_audit_event_actor_type", "ck_audit_event_outcome");

    try (Connection c = SharedPostgres.connect(SharedPostgres.CONTAINER.getJdbcUrl());
        Statement s = c.createStatement()) {
      assertRejected(
          s, AuditIT.insert("'ROBOT'", "NULL", "'SUCCESS'"), "ck_audit_event_actor_type");
      assertRejected(s, AuditIT.insert("'SYSTEM'", "NULL", "'MAYBE'"), "ck_audit_event_outcome");
      s.execute(AuditIT.insert("'SEED'", "NULL", "'REJECTED'"));
    }
  }

  private static void assertRejected(Statement s, String sql, String constraint) {
    assertThatThrownBy(() -> s.execute(sql))
        .isInstanceOf(SQLException.class)
        .hasMessageContaining(constraint);
  }
}
