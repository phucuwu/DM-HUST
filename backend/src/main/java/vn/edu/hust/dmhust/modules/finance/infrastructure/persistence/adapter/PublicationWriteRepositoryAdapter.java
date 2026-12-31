package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;

@Repository
public class PublicationWriteRepositoryAdapter implements PublicationWriteRepository {
  private static final String INSERT_LEDGER_SQL =
      """
      INSERT INTO finance_ledger_event(
        id,invoice_id,kind,signed_amount,source_id,actor_id,ledger_revision,event_ordinal,posted_at)
      SELECT u.id,u.invoice_id,u.kind,u.signed_amount,u.source_id,u.actor_id,?,u.event_ordinal,?
      FROM UNNEST(?::uuid[],?::uuid[],?::text[],?::numeric[],?::uuid[],?::uuid[],?::int[])
        AS u(id,invoice_id,kind,signed_amount,source_id,actor_id,event_ordinal)
      """;
  private static final String INSERT_OUTCOME_SQL =
      """
      INSERT INTO finance_outcome(
        event_id,source_id,source_revision,owner,recipient,audience,type,stream,position,
        corrects_event_id,record_type,record_ref,ledger_revision,posted_at)
      SELECT u.event_id,u.source_id,u.source_revision,u.owner,u.recipient,u.audience,u.type,
             u.stream,u.position,u.corrects_event_id,u.record_type,u.record_ref,?,?
      FROM UNNEST(
        ?::uuid[],?::uuid[],?::text[],?::uuid[],?::uuid[],?::text[],?::text[],
        ?::text[],?::bigint[],?::uuid[],?::text[],?::text[])
        AS u(event_id,source_id,source_revision,owner,recipient,audience,type,
             stream,position,corrects_event_id,record_type,record_ref)
      """;

  private record StreamPositions(long notice, long readiness) {}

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
    var postedTimestamp = Timestamp.from(postedAt);
    if (!entries.isEmpty()) insertLedgerEvents(entries, revision, postedTimestamp);
    var positions =
        notices.isEmpty()
            ? new StreamPositions(fence.noticePosition(), fence.readinessPosition())
            : insertOutcomes(
                notices,
                fence.noticePosition(),
                fence.readinessPosition(),
                revision,
                postedTimestamp);
    jdbc.update(
        """
        UPDATE finance_publication_fence SET ledger_revision=:revision,last_posted_at=:posted,
          last_notice_position=:notice,last_readiness_position=:readiness WHERE id=1
        """,
        new MapSqlParameterSource("revision", revision)
            .addValue("posted", postedTimestamp)
            .addValue("notice", positions.notice())
            .addValue("readiness", positions.readiness()));
    return new Published(revision, postedAt, positions.notice(), positions.readiness());
  }

  private void insertLedgerEvents(List<Posting> entries, long revision, Timestamp postedAt) {
    int n = entries.size();
    var ids = new UUID[n];
    var invoiceIds = new UUID[n];
    var kinds = new String[n];
    var amounts = new BigDecimal[n];
    var sourceIds = new UUID[n];
    var actorIds = new UUID[n];
    var ordinals = new Integer[n];
    for (int i = 0; i < n; i++) {
      var entry = entries.get(i);
      ids[i] = entry.id();
      invoiceIds[i] = entry.invoiceId();
      kinds[i] = entry.kind().name();
      amounts[i] = new BigDecimal(entry.signedAmount());
      sourceIds[i] = entry.sourceId();
      actorIds[i] = entry.actorId();
      ordinals[i] = i;
    }
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(INSERT_LEDGER_SQL)) {
                    ps.setLong(1, revision);
                    ps.setTimestamp(2, postedAt);
                    ps.setArray(3, connection.createArrayOf("uuid", ids));
                    ps.setArray(4, connection.createArrayOf("uuid", invoiceIds));
                    ps.setArray(5, connection.createArrayOf("text", kinds));
                    ps.setArray(6, connection.createArrayOf("numeric", amounts));
                    ps.setArray(7, connection.createArrayOf("uuid", sourceIds));
                    ps.setArray(8, connection.createArrayOf("uuid", actorIds));
                    ps.setArray(9, connection.createArrayOf("int4", ordinals));
                    int inserted = ps.executeUpdate();
                    if (inserted != n)
                      throw new IllegalStateException(
                          "Expected " + n + " ledger events inserted, got " + inserted);
                  }
                  return null;
                });
  }

  private StreamPositions insertOutcomes(
      List<Outcome> notices,
      long startNotice,
      long startReadiness,
      long revision,
      Timestamp postedAt) {
    int n = notices.size();
    var eventIds = new UUID[n];
    var sourceIds = new UUID[n];
    var sourceRevisions = new String[n];
    var owners = new UUID[n];
    var recipients = new UUID[n];
    var audiences = new String[n];
    var types = new String[n];
    var streams = new String[n];
    var positions = new Long[n];
    var corrects = new UUID[n];
    var recordTypes = new String[n];
    var recordRefs = new String[n];
    long noticePosition = startNotice;
    long readinessPosition = startReadiness;
    for (int i = 0; i < n; i++) {
      var event = notices.get(i);
      Long position =
          switch (event.stream()) {
            case NOTICE -> noticePosition = Math.incrementExact(noticePosition);
            case READINESS -> readinessPosition = Math.incrementExact(readinessPosition);
            case INTERNAL -> null;
          };
      eventIds[i] = event.eventId();
      sourceIds[i] = event.sourceId();
      sourceRevisions[i] = event.sourceRevision();
      owners[i] = event.owner();
      recipients[i] = event.recipient();
      audiences[i] = event.audience();
      types[i] = event.type();
      streams[i] = event.stream().name();
      positions[i] = position;
      corrects[i] = event.correctsEventId();
      recordTypes[i] = event.recordType();
      recordRefs[i] = event.recordRef();
    }
    jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<Void>)
                connection -> {
                  try (PreparedStatement ps = connection.prepareStatement(INSERT_OUTCOME_SQL)) {
                    ps.setLong(1, revision);
                    ps.setTimestamp(2, postedAt);
                    ps.setArray(3, connection.createArrayOf("uuid", eventIds));
                    ps.setArray(4, connection.createArrayOf("uuid", sourceIds));
                    ps.setArray(5, connection.createArrayOf("text", sourceRevisions));
                    ps.setArray(6, connection.createArrayOf("uuid", owners));
                    ps.setArray(7, connection.createArrayOf("uuid", recipients));
                    ps.setArray(8, connection.createArrayOf("text", audiences));
                    ps.setArray(9, connection.createArrayOf("text", types));
                    ps.setArray(10, connection.createArrayOf("text", streams));
                    ps.setArray(11, connection.createArrayOf("bigint", positions));
                    ps.setArray(12, connection.createArrayOf("uuid", corrects));
                    ps.setArray(13, connection.createArrayOf("text", recordTypes));
                    ps.setArray(14, connection.createArrayOf("text", recordRefs));
                    int inserted = ps.executeUpdate();
                    if (inserted != n)
                      throw new IllegalStateException(
                          "Expected " + n + " outcomes inserted, got " + inserted);
                  }
                  return null;
                });
    return new StreamPositions(noticePosition, readinessPosition);
  }
}
