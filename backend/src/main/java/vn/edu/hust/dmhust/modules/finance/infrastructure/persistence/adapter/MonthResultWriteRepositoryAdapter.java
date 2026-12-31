package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigInteger;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Outcome;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;

@Repository
public class MonthResultWriteRepositoryAdapter implements MonthResultWriteRepository {
  private record Existing(
      UUID id,
      UUID studentAccountId,
      LocalDate billingMonth,
      long revision,
      String state,
      UUID currentRevisionId) {}

  private record InsertResultRow(UUID resultId, UUID studentAccountId, UUID revId) {}

  private record UpdateResultRow(
      UUID resultId, long expectedRevision, long nextRevision, UUID revId) {}

  private record RevisionInsertRow(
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

  private final NamedParameterJdbcOperations jdbc;
  private final PublicationWriteRepository publication;

  public MonthResultWriteRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, PublicationWriteRepository publication) {
    this.jdbc = jdbc;
    this.publication = publication;
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  // TRACE: US-S2-F15-009 AC-S2-F15-009-03
  @Override
  public List<SavedPreview> savePreviews(List<Preview> previews, UUID actor, Instant recordedAt) {
    requireTransaction();
    Objects.requireNonNull(actor);
    var at = Objects.requireNonNull(recordedAt).truncatedTo(ChronoUnit.MICROS);
    var input = List.copyOf(previews);
    if (input.isEmpty()
        || input.size() > 250
        || input.stream().map(Preview::studentAccountId).distinct().count() != input.size()
        || input.stream().anyMatch(v -> !v.billingMonth().equals(input.getFirst().billingMonth())))
      throw new IllegalArgumentException("Invalid selected preview batch");
    var billingMonth = input.getFirst().billingMonth();
    if (billingMonth.getDayOfMonth() != 1)
      throw new IllegalArgumentException("Invalid month-result preview input");
    var ordered =
        input.stream().sorted(Comparator.comparing(v -> v.studentAccountId().toString())).toList();
    var correctionIds = new LinkedHashSet<UUID>();
    var studentIds = new UUID[ordered.size()];
    for (int i = 0; i < ordered.size(); i++) {
      var v = ordered.get(i);
      if (Objects.requireNonNull(v.basisJson()).isBlank()
          || Objects.requireNonNull(v.sourceCoverageJson()).isBlank())
        throw new IllegalArgumentException("Invalid month-result preview input");
      studentIds[i] = v.studentAccountId();
      if (v.sourceCorrectionId() != null) correctionIds.add(v.sourceCorrectionId());
    }
    var timestamp = Timestamp.from(at);
    if (!correctionIds.isEmpty()) verifyCorrections(correctionIds, timestamp);
    var existingByStudent = lockExisting(billingMonth, studentIds);
    var previousRecordedAt =
        existingByStudent.isEmpty()
            ? Map.<UUID, Instant>of()
            : fetchPreviousRecordedAt(existingByStudent.values());
    for (var current : existingByStudent.values()) {
      var previous = previousRecordedAt.get(current.currentRevisionId());
      if (previous == null || previous.isAfter(at))
        throw new IllegalArgumentException("Preview recording precedes current result revision");
    }

    var toInsert = new ArrayList<InsertResultRow>();
    var toUpdate = new ArrayList<UpdateResultRow>();
    var revisions = new ArrayList<RevisionInsertRow>();
    var saved = new ArrayList<SavedPreview>(ordered.size());
    for (var v : ordered) {
      var current = existingByStudent.get(v.studentAccountId());
      if (current == null) {
        var resultId = UUID.randomUUID();
        var revId = UUID.randomUUID();
        toInsert.add(new InsertResultRow(resultId, v.studentAccountId(), revId));
        revisions.add(
            new RevisionInsertRow(
                revId,
                resultId,
                1L,
                v.basisJson(),
                v.sourceCoverageJson(),
                v.sourceCorrectionId()));
        saved.add(
            new SavedPreview(
                resultId, v.studentAccountId(), billingMonth, 1L, "PREVIEW", revId, false));
      } else if (!current.state().equals("PREVIEW")) {
        saved.add(
            new SavedPreview(
                current.id(),
                v.studentAccountId(),
                billingMonth,
                current.revision(),
                current.state(),
                current.currentRevisionId(),
                true));
      } else {
        long nextRevision = Math.incrementExact(current.revision());
        var nextRevId = UUID.randomUUID();
        toUpdate.add(
            new UpdateResultRow(current.id(), current.revision(), nextRevision, nextRevId));
        revisions.add(
            new RevisionInsertRow(
                nextRevId,
                current.id(),
                nextRevision,
                v.basisJson(),
                v.sourceCoverageJson(),
                v.sourceCorrectionId()));
        saved.add(
            new SavedPreview(
                current.id(),
                v.studentAccountId(),
                billingMonth,
                nextRevision,
                "PREVIEW",
                nextRevId,
                false));
      }
    }
    if (!toInsert.isEmpty()) insertResults(toInsert, billingMonth);
    if (!toUpdate.isEmpty()) updateResults(toUpdate);
    if (!revisions.isEmpty()) insertRevisions(revisions, actor, timestamp);
    publishStates(saved, actor, at);
    return List.copyOf(saved);
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  @Override
  public SavedPreview savePreview(
      UUID studentAccountId,
      LocalDate billingMonth,
      String basisJson,
      String sourceCoverageJson,
      UUID sourceCorrectionId,
      UUID actor,
      Instant recordedAt) {
    return savePreviews(
            List.of(
                new Preview(
                    studentAccountId,
                    billingMonth,
                    basisJson,
                    sourceCoverageJson,
                    sourceCorrectionId)),
            actor,
            recordedAt)
        .getFirst();
  }

  private void verifyCorrections(Set<UUID> correctionIds, Timestamp at) {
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

  private Map<UUID, Existing> lockExisting(LocalDate billingMonth, UUID[] studentIds) {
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

  private Map<UUID, Instant> fetchPreviousRecordedAt(Collection<Existing> existing) {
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

  private void insertResults(List<InsertResultRow> rows, LocalDate billingMonth) {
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

  private void updateResults(List<UpdateResultRow> rows) {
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

  private void insertRevisions(List<RevisionInsertRow> rows, UUID actor, Timestamp recordedAt) {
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

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-009-02 AC-S2-F15-009-03
  @Override
  public ReopenedResult reopen(
      UUID resultId,
      long expectedRevision,
      UUID sourceCorrectionId,
      String basisJson,
      String sourceCoverageJson,
      UUID actor,
      Instant recordedAt) {
    requireTransaction();
    Objects.requireNonNull(resultId);
    Objects.requireNonNull(sourceCorrectionId);
    Objects.requireNonNull(actor);
    var at = Objects.requireNonNull(recordedAt).truncatedTo(ChronoUnit.MICROS);
    if (expectedRevision < 1
        || expectedRevision == Long.MAX_VALUE
        || Objects.requireNonNull(basisJson).isBlank()
        || Objects.requireNonNull(sourceCoverageJson).isBlank())
      throw new IllegalArgumentException("Invalid month-result reopen input");

    var rows =
        jdbc.query(
            """
            SELECT m.id,m.student_account_id,m.billing_month,m.revision,m.state,m.current_revision_id
            FROM finance_month_result m
            JOIN finance_month_result_revision r
              ON r.id=m.current_revision_id AND r.result_id=m.id
                AND r.revision=m.revision AND r.state=m.state AND r.recorded_at<=:at
            JOIN finance_source_correction c ON c.id=:correction
            JOIN finance_evidence e ON e.id=c.evidence_reference
            WHERE m.id=:id AND c.recorded_at<=:at AND e.kind='CORRECTION' AND e.created_at<=c.recorded_at
            FOR UPDATE OF m
            """,
            new MapSqlParameterSource("id", resultId)
                .addValue("correction", sourceCorrectionId)
                .addValue("at", Timestamp.from(at)),
            (rs, n) ->
                new Existing(
                    rs.getObject("id", UUID.class),
                    rs.getObject("student_account_id", UUID.class),
                    rs.getDate("billing_month").toLocalDate(),
                    rs.getLong("revision"),
                    rs.getString("state"),
                    rs.getObject("current_revision_id", UUID.class)));
    if (rows.size() != 1)
      throw new IllegalArgumentException("Unknown month result or unverified source correction");
    var current = rows.getFirst();
    if (current.revision() != expectedRevision
        || (!current.state().equals("ISSUED") && !current.state().equals("NO_CHARGE")))
      throw new IllegalArgumentException("Stale revision or result is not completed");

    long nextRevision = expectedRevision + 1;
    var nextRevId = UUID.randomUUID();
    var p =
        new MapSqlParameterSource("id", resultId)
            .addValue("expected", expectedRevision)
            .addValue("next", nextRevision)
            .addValue("revId", nextRevId)
            .addValue("basis", basisJson)
            .addValue("coverage", sourceCoverageJson)
            .addValue("at", Timestamp.from(at))
            .addValue("actor", actor)
            .addValue("correction", sourceCorrectionId);
    int updated =
        jdbc.update(
            """
            UPDATE finance_month_result
            SET revision=:next,state='PREVIEW',current_revision_id=:revId
            WHERE id=:id AND revision=:expected AND state IN ('ISSUED','NO_CHARGE')
            """,
            p);
    if (updated != 1) throw new IllegalStateException("Stale month-result state during reopen");
    jdbc.update(
        """
        INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,
          source_coverage_json,recorded_at,actor_id,source_correction_id)
        VALUES(:revId,:id,:next,'PREVIEW',CAST(:basis AS jsonb),CAST(:coverage AS jsonb),:at,:actor,:correction)
        """,
        p);
    var published =
        publication.publish(
            List.of(
                new Posting(
                    UUID.randomUUID(),
                    null,
                    Kind.RESULT_STATE_CHANGED,
                    BigInteger.ZERO,
                    nextRevId,
                    actor)),
            List.of(
                new Outcome(
                    UUID.randomUUID(),
                    resultId,
                    Long.toString(nextRevision),
                    current.studentAccountId(),
                    null,
                    "ACCOMMODATION",
                    "FINANCIAL_READINESS_CHANGED",
                    Stream.READINESS,
                    null,
                    "MONTH_RESULT",
                    resultId.toString())),
            at);
    return new ReopenedResult(
        resultId,
        current.studentAccountId(),
        current.billingMonth(),
        nextRevision,
        nextRevId,
        published.revision(),
        published.postedAt());
  }

  private static void requireTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Month-result mutation requires a caller write transaction");
  }

  private void publishStates(List<SavedPreview> saved, UUID actor, Instant at) {
    var postings = new ArrayList<Posting>();
    var outcomes = new ArrayList<Outcome>();
    for (var result : saved) {
      if (result.preservedCompleted()) continue;
      postings.add(
          new Posting(
              UUID.randomUUID(),
              null,
              Kind.RESULT_STATE_CHANGED,
              BigInteger.ZERO,
              result.currentRevisionId(),
              actor));
      outcomes.add(
          new Outcome(
              UUID.randomUUID(),
              result.resultId(),
              Long.toString(result.revision()),
              result.studentAccountId(),
              null,
              "ACCOMMODATION",
              "FINANCIAL_READINESS_CHANGED",
              Stream.READINESS,
              null,
              "MONTH_RESULT",
              result.resultId().toString()));
    }
    if (!postings.isEmpty()) publication.publish(postings, outcomes, at);
  }
}
