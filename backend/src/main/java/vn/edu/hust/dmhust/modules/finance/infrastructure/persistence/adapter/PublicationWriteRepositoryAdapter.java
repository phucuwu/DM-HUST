package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;

@Repository
public class PublicationWriteRepositoryAdapter implements PublicationWriteRepository {
  private static final int BATCH_SIZE = 100;
  private final NamedParameterJdbcOperations jdbc;

  public PublicationWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-010 AC-S2-F15-010-02 BR-S2-NOT-01
  // TRACE: US-S2-F15-006 AC-S2-F15-006-06 US-S2-F15-009 AC-S2-F15-009-03
  @Override
  public Published publish(List<Posting> postings, List<Outcome> outcomes, Instant requestedAt) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Publication requires a read-write caller transaction");
    var entries = List.copyOf(postings);
    var notices = List.copyOf(outcomes);
    if (entries.isEmpty() && notices.isEmpty())
      throw new IllegalArgumentException("Empty publication");
    var requested = Objects.requireNonNull(requestedAt).truncatedTo(ChronoUnit.MICROS);
    var fence =
        jdbc.queryForObject(
            """
            SELECT ledger_revision,last_posted_at,last_notice_position,last_readiness_position
            FROM finance_publication_fence WHERE id=1 FOR UPDATE
            """,
            new MapSqlParameterSource(),
            (rs, n) ->
                new Published(
                    rs.getLong("ledger_revision"),
                    rs.getTimestamp("last_posted_at") == null
                        ? Instant.MIN
                        : rs.getTimestamp("last_posted_at").toInstant(),
                    rs.getLong("last_notice_position"),
                    rs.getLong("last_readiness_position")));
    if (fence == null) throw new IllegalStateException("Missing publication fence");
    long revision = Math.incrementExact(fence.revision());
    var postedAt = requested.isBefore(fence.postedAt()) ? fence.postedAt() : requested;
    for (int start = 0; start < entries.size(); ) {
      var batch = new SqlParameterSource[Math.min(BATCH_SIZE, entries.size() - start)];
      for (int i = 0; i < batch.length; i++) {
        var entry = entries.get(start + i);
        batch[i] =
            new MapSqlParameterSource("id", entry.id())
                .addValue("invoice", entry.invoiceId())
                .addValue("kind", entry.kind().name())
                .addValue("amount", new java.math.BigDecimal(entry.signedAmount()))
                .addValue("source", entry.sourceId())
                .addValue("actor", entry.actorId())
                .addValue("revision", revision)
                .addValue("ordinal", start + i)
                .addValue("posted", Timestamp.from(postedAt));
      }
      jdbc.batchUpdate(
          """
          INSERT INTO finance_ledger_event(id,invoice_id,kind,signed_amount,source_id,actor_id,ledger_revision,event_ordinal,posted_at)
          VALUES (:id,:invoice,:kind,:amount,:source,:actor,:revision,:ordinal,:posted)
          """,
          batch);
      start += batch.length;
    }
    long noticePosition = fence.noticePosition(), readinessPosition = fence.readinessPosition();
    for (int start = 0; start < notices.size(); ) {
      var batch = new SqlParameterSource[Math.min(BATCH_SIZE, notices.size() - start)];
      for (int i = 0; i < batch.length; i++) {
        var event = notices.get(start + i);
        Long position =
            switch (event.stream()) {
              case NOTICE -> noticePosition = Math.incrementExact(noticePosition);
              case READINESS -> readinessPosition = Math.incrementExact(readinessPosition);
              case INTERNAL -> null;
            };
        batch[i] =
            new MapSqlParameterSource("id", event.eventId())
                .addValue("source", event.sourceId())
                .addValue("sourceRevision", event.sourceRevision())
                .addValue("owner", event.owner())
                .addValue("recipient", event.recipient())
                .addValue("audience", event.audience())
                .addValue("type", event.type())
                .addValue("stream", event.stream().name())
                .addValue("position", position)
                .addValue("corrects", event.correctsEventId())
                .addValue("recordType", event.recordType())
                .addValue("recordRef", event.recordRef())
                .addValue("revision", revision)
                .addValue("posted", Timestamp.from(postedAt));
      }
      jdbc.batchUpdate(
          """
          INSERT INTO finance_outcome(event_id,source_id,source_revision,owner,recipient,audience,type,stream,position,corrects_event_id,record_type,record_ref,ledger_revision,posted_at)
          VALUES (:id,:source,:sourceRevision,:owner,:recipient,:audience,:type,:stream,:position,:corrects,:recordType,:recordRef,:revision,:posted)
          """,
          batch);
      start += batch.length;
    }
    jdbc.update(
        """
        UPDATE finance_publication_fence SET ledger_revision=:revision,last_posted_at=:posted,
          last_notice_position=:notice,last_readiness_position=:readiness WHERE id=1
        """,
        new MapSqlParameterSource("revision", revision)
            .addValue("posted", Timestamp.from(postedAt))
            .addValue("notice", noticePosition)
            .addValue("readiness", readinessPosition));
    return new Published(revision, postedAt, noticePosition, readinessPosition);
  }
}
