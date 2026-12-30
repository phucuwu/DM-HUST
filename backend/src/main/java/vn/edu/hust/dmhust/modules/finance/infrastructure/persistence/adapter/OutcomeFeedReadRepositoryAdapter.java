package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository;

@Repository
public class OutcomeFeedReadRepositoryAdapter implements OutcomeFeedReadRepository {
  private record Snapshot(long head, long revision, Entry event) {}

  private final NamedParameterJdbcOperations jdbc;

  public OutcomeFeedReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-010 AC-S2-F15-010-02 BR-S2-NOT-01
  // TRACE: US-S2-F15-006 AC-S2-F15-006-06 US-S2-F15-009 AC-S2-F15-009-03
  @Override
  public Page readAfter(Stream stream, long position, int limit) {
    Objects.requireNonNull(stream);
    int maximum = stream == Stream.NOTICE ? 200 : 100;
    if (position < 0 || limit < 1 || limit > maximum)
      throw new IllegalArgumentException("Invalid feed cursor or limit");
    var p =
        new MapSqlParameterSource("stream", stream.name())
            .addValue("position", position)
            .addValue("limit", limit);
    var rows =
        jdbc.query(
            """
            WITH head AS (
              SELECT CASE WHEN :stream='NOTICE' THEN last_notice_position
                          ELSE last_readiness_position END AS committed_head,
                     ledger_revision AS committed_revision
              FROM finance_publication_fence WHERE id=1
            )
            SELECT h.committed_head,h.committed_revision,e.*
            FROM head h LEFT JOIN LATERAL (
              SELECT position,event_id,type,owner,record_type,record_ref,posted_at,corrects_event_id,ledger_revision
              FROM finance_outcome
              WHERE stream=:stream AND position>:position AND position<=h.committed_head
              ORDER BY position LIMIT :limit
            ) e ON TRUE ORDER BY e.position
            """,
            p,
            (rs, n) -> {
              Entry entry =
                  rs.getObject("position") == null
                      ? null
                      : new Entry(
                          rs.getLong("position"),
                          rs.getObject("event_id", UUID.class),
                          rs.getString("type"),
                          rs.getObject("owner", UUID.class),
                          rs.getString("record_type"),
                          rs.getString("record_ref"),
                          rs.getTimestamp("posted_at").toInstant(),
                          rs.getObject("corrects_event_id", UUID.class),
                          rs.getLong("ledger_revision"));
              return new Snapshot(
                  rs.getLong("committed_head"), rs.getLong("committed_revision"), entry);
            });
    if (rows.isEmpty()) throw new IllegalStateException("Missing publication fence");
    var snapshot = rows.getFirst();
    if (position > snapshot.head())
      throw new IllegalArgumentException("Cursor exceeds committed stream");
    var events = new ArrayList<Entry>();
    long cursor = position;
    for (var row : rows) {
      var event = row.event();
      if (event == null) continue;
      if (event.position() != Math.incrementExact(cursor)
          || event.financeRevision() < 1
          || event.financeRevision() > snapshot.revision())
        throw new IllegalStateException("Incomplete or inconsistent committed feed");
      if (stream == Stream.READINESS && !"FINANCIAL_READINESS_CHANGED".equals(event.kind()))
        throw new IllegalStateException("Unknown readiness event kind");
      events.add(event);
      cursor = event.position();
    }
    if (events.size() < limit && cursor != snapshot.head())
      throw new IllegalStateException("Missing committed stream entries");
    return new Page(events, cursor);
  }
}
