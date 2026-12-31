package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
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
    if (!correctionIds.isEmpty())
      MonthResultBatchSql.verifyCorrections(jdbc, correctionIds, timestamp);
    var existingByStudent = MonthResultBatchSql.lockExisting(jdbc, billingMonth, studentIds);
    var previousRecordedAt =
        existingByStudent.isEmpty()
            ? Map.<UUID, Instant>of()
            : MonthResultBatchSql.fetchPreviousRecordedAt(jdbc, existingByStudent.values());
    for (var current : existingByStudent.values()) {
      var previous = previousRecordedAt.get(current.currentRevisionId());
      if (previous == null || previous.isAfter(at))
        throw new IllegalArgumentException("Preview recording precedes current result revision");
    }

    var toInsert = new ArrayList<MonthResultBatchSql.InsertResultRow>();
    var toUpdate = new ArrayList<MonthResultBatchSql.UpdateResultRow>();
    var revisions = new ArrayList<MonthResultBatchSql.RevisionInsertRow>();
    var saved = new ArrayList<SavedPreview>(ordered.size());
    for (var v : ordered) {
      var current = existingByStudent.get(v.studentAccountId());
      if (current == null) {
        var resultId = UUID.randomUUID();
        var revId = UUID.randomUUID();
        toInsert.add(
            new MonthResultBatchSql.InsertResultRow(resultId, v.studentAccountId(), revId));
        revisions.add(
            new MonthResultBatchSql.RevisionInsertRow(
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
            new MonthResultBatchSql.UpdateResultRow(
                current.id(), current.revision(), nextRevision, nextRevId));
        revisions.add(
            new MonthResultBatchSql.RevisionInsertRow(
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
    if (!toInsert.isEmpty()) MonthResultBatchSql.insertResults(jdbc, toInsert, billingMonth);
    if (!toUpdate.isEmpty()) MonthResultBatchSql.updateResults(jdbc, toUpdate);
    if (!revisions.isEmpty())
      MonthResultBatchSql.insertRevisions(jdbc, revisions, actor, timestamp);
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
                new MonthResultBatchSql.Existing(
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
