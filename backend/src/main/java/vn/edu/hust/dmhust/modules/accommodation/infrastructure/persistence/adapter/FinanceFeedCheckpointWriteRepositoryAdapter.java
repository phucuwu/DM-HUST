package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.FinanceFeedCheckpointWriteRepository;

@Repository
public class FinanceFeedCheckpointWriteRepositoryAdapter
    implements FinanceFeedCheckpointWriteRepository {

  private final JdbcOperations jdbc;

  public FinanceFeedCheckpointWriteRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public long position(String feed) {
    Long position =
        jdbc.queryForObject(
            "SELECT COALESCE(max(position), 0) FROM finance_feed_checkpoint WHERE feed_name = ?",
            Long.class,
            feed);
    return position == null ? 0 : position;
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-04
  @Override
  public void advance(String feed, long position, Instant now) {
    jdbc.update(
        "INSERT INTO finance_feed_checkpoint (feed_name, position, updated_at) VALUES (?, ?, ?)"
            + " ON CONFLICT (feed_name) DO UPDATE"
            + " SET position = EXCLUDED.position, updated_at = EXCLUDED.updated_at"
            + " WHERE finance_feed_checkpoint.position < EXCLUDED.position",
        feed,
        position,
        Timestamp.from(now));
  }
}
