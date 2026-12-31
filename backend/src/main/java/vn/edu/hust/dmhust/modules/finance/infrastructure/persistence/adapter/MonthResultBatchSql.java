package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

/** Batched PostgreSQL {@code UNNEST} statements for {@link MonthResultWriteRepositoryAdapter}. */
final class MonthResultBatchSql {

  record Existing(
      UUID id,
      UUID studentAccountId,
      LocalDate billingMonth,
      long revision,
      String state,
      UUID currentRevisionId) {}

  record InsertResultRow(UUID resultId, UUID studentAccountId, UUID revId) {}

  record UpdateResultRow(UUID resultId, long expectedRevision, long nextRevision, UUID revId) {}

  record RevisionInsertRow(
      UUID revId,
      UUID resultId,
      long revision,
      String basisJson,
      String sourceCoverageJson,
      UUID sourceCorrectionId) {}

  private static final String VERIFY_CORRECTIONS_SQL =
      """
      SELECT c.id
      FROM finance_source_correction c
      JOIN finance_evidence e ON e.id=c.evidence_reference
      WHERE c.id=ANY(?::uuid[]) AND c.recorded_at<=?
        AND e.kind='CORRECTION' AND e.created_at<=c.recorded_at
      """;
  private static final String LOCK_EXISTING_SQL =
      """
      SELECT id,student_account_id,billing_month,revision,state,current_revision_id
      FROM finance_month_result
      WHERE billing_month=? AND student_account_id=ANY(?::uuid[])
      ORDER BY student_account_id
      FOR UPDATE
      """;
  private static final String SELECT_PREVIOUS_RECORDED_AT_SQL =
      """
      SELECT r.id,r.recorded_at
      FROM UNNEST(?::uuid[],?::uuid[],?::bigint[],?::text[])
        AS u(id,result_id,revision,state)
      JOIN finance_month_result_revision r
        ON r.id=u.id AND r.result_id=u.result_id AND r.revision=u.revision AND r.state=u.state
      """;
  private static final String INSERT_RESULT_SQL =
      """
      INSERT INTO finance_month_result(
        id,student_account_id,billing_month,revision,state,current_revision_id)
      SELECT u.id,u.student_account_id,?,1,'PREVIEW',u.current_revision_id
      FROM UNNEST(?::uuid[],?::uuid[],?::uuid[])
        AS u(id,student_account_id,current_revision_id)
      """;
  private static final String UPDATE_RESULT_SQL =
      """
      UPDATE finance_month_result m
      SET revision=u.next_revision,current_revision_id=u.rev_id
      FROM UNNEST(?::uuid[],?::bigint[],?::bigint[],?::uuid[])
        AS u(id,expected_revision,next_revision,rev_id)
      WHERE m.id=u.id AND m.revision=u.expected_revision AND m.state='PREVIEW'
      """;
  private static final String INSERT_REVISION_SQL =
      """
      INSERT INTO finance_month_result_revision(
        id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id,
        source_correction_id)
      SELECT u.id,u.result_id,u.revision,'PREVIEW',u.basis_json::jsonb,
             u.source_coverage_json::jsonb,?,?,u.source_correction_id
      FROM UNNEST(?::uuid[],?::uuid[],?::bigint[],?::text[],?::text[],?::uuid[])
        AS u(id,result_id,revision,basis_json,source_coverage_json,source_correction_id)
      """;

  private MonthResultBatchSql() {}

  static void verifyCorrections(
      NamedParameterJdbcOperations jdbc, Set<UUID> correctionIds, Timestamp at) {
    var ids = correctionIds.toArray(UUID[]::new);
    Integer count =
        jdbc.getJdbcOperations()
            .execute(
                (ConnectionCallback<Integer>)
                    connection -> {
                      int matched = 0;
                      try (PreparedStatement ps =
                          connection.prepareStatement(VERIFY_CORRECTIONS_SQL)) {
                        ps.setArray(1, connection.createArrayOf("uuid", ids));
                        ps.setTimestamp(2, at);
                        try (ResultSet rs = ps.executeQuery()) {
                          while (rs.next()) matched++;
                        }
                      }
                      return matched;
                    });
    if (count == null || count != ids.length)
      throw new IllegalArgumentException("Unverified or future source correction");
  }

  static Map<UUID, Existing> lockExisting(
      NamedParameterJdbcOperations jdbc, LocalDate billingMonth, UUID[] studentIds) {
    return jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Map<UUID, Existing>>)
                connection -> {
                  var found = new LinkedHashMap<UUID, Existing>();
                  try (PreparedStatement ps = connection.prepareStatement(LOCK_EXISTING_SQL)) {
                    ps.setObject(1, billingMonth);
                    ps.setArray(2, connection.createArrayOf("uuid", studentIds));
                    try (ResultSet rs = ps.executeQuery()) {
                      while (rs.next()) {
                        var row =
                            new Existing(
                                rs.getObject("id", UUID.class),
                                rs.getObject("student_account_id", UUID.class),
                                rs.getDate("billing_month").toLocalDate(),
                                rs.getLong("revision"),
                                rs.getString("state"),
                                rs.getObject("current_revision_id", UUID.class));
                        found.put(row.studentAccountId(), row);
                      }
                    }
                  }
                  return found;
                });
  }

  static Map<UUID, Instant> fetchPreviousRecordedAt(
      NamedParameterJdbcOperations jdbc, Collection<Existing> existing) {
    int n = existing.size();
    var revIds = new UUID[n];
    var resultIds = new UUID[n];
    var numbers = new Long[n];
    var states = new String[n];
    int i = 0;
    for (var current : existing) {
      revIds[i] = current.currentRevisionId();
      resultIds[i] = current.id();
      numbers[i] = current.revision();
      states[i] = current.state();
      i++;
    }
    return jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Map<UUID, Instant>>)
                connection -> {
                  var found = new HashMap<UUID, Instant>(n);
                  try (PreparedStatement ps =
                      connection.prepareStatement(SELECT_PREVIOUS_RECORDED_AT_SQL)) {
                    ps.setArray(1, connection.createArrayOf("uuid", revIds));
                    ps.setArray(2, connection.createArrayOf("uuid", resultIds));
                    ps.setArray(3, connection.createArrayOf("bigint", numbers));
                    ps.setArray(4, connection.createArrayOf("text", states));
                    try (ResultSet rs = ps.executeQuery()) {
                      while (rs.next()) {
                        var ts = rs.getTimestamp("recorded_at");
                        if (ts != null) found.put(rs.getObject("id", UUID.class), ts.toInstant());
                      }
                    }
                  }
                  return found;
                });
  }

  static void insertResults(
      NamedParameterJdbcOperations jdbc, List<InsertResultRow> rows, LocalDate billingMonth) {
    int n = rows.size();
    var ids = new UUID[n];
    var studentIds = new UUID[n];
    var revIds = new UUID[n];
    for (int i = 0; i < n; i++) {
      var row = rows.get(i);
      ids[i] = row.resultId();
      studentIds[i] = row.studentAccountId();
      revIds[i] = row.revId();
    }
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(INSERT_RESULT_SQL)) {
                    ps.setObject(1, billingMonth);
                    ps.setArray(2, connection.createArrayOf("uuid", ids));
                    ps.setArray(3, connection.createArrayOf("uuid", studentIds));
                    ps.setArray(4, connection.createArrayOf("uuid", revIds));
                    int inserted = ps.executeUpdate();
                    if (inserted != n)
                      throw new IllegalStateException(
                          "Expected " + n + " month results inserted, got " + inserted);
                  }
                  return null;
                });
  }

  static void updateResults(NamedParameterJdbcOperations jdbc, List<UpdateResultRow> rows) {
    int n = rows.size();
    var ids = new UUID[n];
    var expected = new Long[n];
    var next = new Long[n];
    var revIds = new UUID[n];
    for (int i = 0; i < n; i++) {
      var row = rows.get(i);
      ids[i] = row.resultId();
      expected[i] = row.expectedRevision();
      next[i] = row.nextRevision();
      revIds[i] = row.revId();
    }
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(UPDATE_RESULT_SQL)) {
                    ps.setArray(1, connection.createArrayOf("uuid", ids));
                    ps.setArray(2, connection.createArrayOf("bigint", expected));
                    ps.setArray(3, connection.createArrayOf("bigint", next));
                    ps.setArray(4, connection.createArrayOf("uuid", revIds));
                    int updated = ps.executeUpdate();
                    if (updated != n)
                      throw new IllegalStateException("Concurrent month-result preview mutation");
                  }
                  return null;
                });
  }

  static void insertRevisions(
      NamedParameterJdbcOperations jdbc,
      List<RevisionInsertRow> rows,
      UUID actor,
      Timestamp recordedAt) {
    int n = rows.size();
    var ids = new UUID[n];
    var resultIds = new UUID[n];
    var numbers = new Long[n];
    var bases = new String[n];
    var coverages = new String[n];
    var corrections = new UUID[n];
    for (int i = 0; i < n; i++) {
      var row = rows.get(i);
      ids[i] = row.revId();
      resultIds[i] = row.resultId();
      numbers[i] = row.revision();
      bases[i] = row.basisJson();
      coverages[i] = row.sourceCoverageJson();
      corrections[i] = row.sourceCorrectionId();
    }
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(INSERT_REVISION_SQL)) {
                    ps.setTimestamp(1, recordedAt);
                    ps.setObject(2, actor);
                    ps.setArray(3, connection.createArrayOf("uuid", ids));
                    ps.setArray(4, connection.createArrayOf("uuid", resultIds));
                    ps.setArray(5, connection.createArrayOf("bigint", numbers));
                    ps.setArray(6, connection.createArrayOf("text", bases));
                    ps.setArray(7, connection.createArrayOf("text", coverages));
                    ps.setArray(8, connection.createArrayOf("uuid", corrections));
                    int inserted = ps.executeUpdate();
                    if (inserted != n)
                      throw new IllegalStateException(
                          "Expected " + n + " month-result revisions inserted, got " + inserted);
                  }
                  return null;
                });
  }
}
