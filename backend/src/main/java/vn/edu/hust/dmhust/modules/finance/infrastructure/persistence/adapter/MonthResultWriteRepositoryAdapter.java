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
  private record Existing(
      UUID id,
      UUID studentAccountId,
      LocalDate billingMonth,
      long revision,
      String state,
      UUID currentRevisionId) {}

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
    var ordered =
        input.stream().sorted(Comparator.comparing(v -> v.studentAccountId().toString())).toList();
    var saved = new ArrayList<SavedPreview>();
    for (var v : ordered)
      saved.add(
          savePreviewState(
              v.studentAccountId(),
              v.billingMonth(),
              v.basisJson(),
              v.sourceCoverageJson(),
              v.sourceCorrectionId(),
              actor,
              at));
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

  private SavedPreview savePreviewState(
      UUID studentAccountId,
      LocalDate billingMonth,
      String basisJson,
      String sourceCoverageJson,
      UUID sourceCorrectionId,
      UUID actor,
      Instant recordedAt) {
    requireTransaction();
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(actor);
    var at = Objects.requireNonNull(recordedAt).truncatedTo(ChronoUnit.MICROS);
    if (billingMonth.getDayOfMonth() != 1
        || Objects.requireNonNull(basisJson).isBlank()
        || Objects.requireNonNull(sourceCoverageJson).isBlank())
      throw new IllegalArgumentException("Invalid month-result preview input");

    if (sourceCorrectionId != null) {
      Boolean verified =
          jdbc.queryForObject(
              """
              SELECT EXISTS(
                SELECT 1 FROM finance_source_correction c
                JOIN finance_evidence e ON e.id=c.evidence_reference
                WHERE c.id=:correction AND c.recorded_at<=:at
                  AND e.kind='CORRECTION' AND e.created_at<=c.recorded_at)
              """,
              new MapSqlParameterSource("correction", sourceCorrectionId)
                  .addValue("at", Timestamp.from(at)),
              Boolean.class);
      if (!Boolean.TRUE.equals(verified))
        throw new IllegalArgumentException("Unverified or future source correction");
    }

    var existing =
        jdbc.query(
            """
            SELECT id,student_account_id,billing_month,revision,state,current_revision_id
            FROM finance_month_result
            WHERE student_account_id=:student AND billing_month=:month
            FOR UPDATE
            """,
            new MapSqlParameterSource("student", studentAccountId).addValue("month", billingMonth),
            (rs, n) ->
                new Existing(
                    rs.getObject("id", UUID.class),
                    rs.getObject("student_account_id", UUID.class),
                    rs.getDate("billing_month").toLocalDate(),
                    rs.getLong("revision"),
                    rs.getString("state"),
                    rs.getObject("current_revision_id", UUID.class)));

    if (existing.isEmpty()) {
      var resultId = UUID.randomUUID();
      var revId = UUID.randomUUID();
      var p =
          new MapSqlParameterSource("id", resultId)
              .addValue("student", studentAccountId)
              .addValue("month", billingMonth)
              .addValue("revId", revId)
              .addValue("basis", basisJson)
              .addValue("coverage", sourceCoverageJson)
              .addValue("at", Timestamp.from(at))
              .addValue("actor", actor)
              .addValue("correction", sourceCorrectionId);
      jdbc.update(
          """
          INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id)
          VALUES(:id,:student,:month,1,'PREVIEW',:revId)
          """,
          p);
      jdbc.update(
          """
          INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,
            source_coverage_json,recorded_at,actor_id,source_correction_id)
          VALUES(:revId,:id,1,'PREVIEW',CAST(:basis AS jsonb),CAST(:coverage AS jsonb),:at,:actor,:correction)
          """,
          p);
      return new SavedPreview(
          resultId, studentAccountId, billingMonth, 1L, "PREVIEW", revId, false);
    }

    var current = existing.getFirst();
    var previousRecordedAt =
        jdbc.queryForObject(
            """
            SELECT recorded_at FROM finance_month_result_revision
            WHERE id=:revision AND result_id=:result AND revision=:number AND state=:state
            """,
            new MapSqlParameterSource("revision", current.currentRevisionId())
                .addValue("result", current.id())
                .addValue("number", current.revision())
                .addValue("state", current.state()),
            (rs, n) -> rs.getTimestamp("recorded_at").toInstant());
    if (previousRecordedAt == null || previousRecordedAt.isAfter(at))
      throw new IllegalArgumentException("Preview recording precedes current result revision");
    if (!current.state().equals("PREVIEW")) {
      return new SavedPreview(
          current.id(),
          studentAccountId,
          billingMonth,
          current.revision(),
          current.state(),
          current.currentRevisionId(),
          true);
    }

    long nextRevision = Math.incrementExact(current.revision());
    var nextRevId = UUID.randomUUID();
    var p =
        new MapSqlParameterSource("id", current.id())
            .addValue("expected", current.revision())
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
            SET revision=:next,current_revision_id=:revId
            WHERE id=:id AND revision=:expected AND state='PREVIEW'
            """,
            p);
    if (updated != 1) throw new IllegalStateException("Concurrent month-result preview mutation");
    jdbc.update(
        """
        INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,
          source_coverage_json,recorded_at,actor_id,source_correction_id)
        VALUES(:revId,:id,:next,'PREVIEW',CAST(:basis AS jsonb),CAST(:coverage AS jsonb),:at,:actor,:correction)
        """,
        p);
    return new SavedPreview(
        current.id(), studentAccountId, billingMonth, nextRevision, "PREVIEW", nextRevId, false);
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
