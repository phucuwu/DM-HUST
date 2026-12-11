package vn.edu.hust.dmhust.platform.ratelimit;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitDecision.Denied;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitDecision.Reason;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitWindow.Event;

/**
 * The PostgreSQL {@link RateLimiter} (S2-PLAT-RL; contract C-06 of S2-F12). It decides and records
 * in one call, inside the caller's transaction, so a caller can never skip the record after an
 * allowed decision, and a rollback counts nothing (07-approval-record-s2-f12.md L-5).
 *
 * <p>Per (policy, key) it takes {@code pg_advisory_xact_lock}, which serializes every application
 * instance; the lock is held until the caller's transaction ends. In the global lock order it is
 * the last tier of the identity part (08 AR-5): take it after your own identity rows. It uses the
 * two-integer key space, which never overlaps the single {@code bigint} keys of other modules.
 *
 * <p>The statements run in a JDBC savepoint on the caller's connection. When the limit state cannot
 * be read or written, including a lock wait beyond {@code lock_timeout}, the savepoint is rolled
 * back and the attempt is denied with {@link Reason#UNAVAILABLE}: fail closed, with no side effect
 * and a usable caller transaction (P-04). A savepoint is used instead of a nested transaction
 * because the JPA transaction manager does not allow nested transactions. Logs name the policy and
 * SQL state only, never a key or subject.
 */
@Component
public final class PostgresRateLimiter implements RateLimiter {

  /** The {@code classid} of every rate-limit advisory lock ("RLMT"). */
  static final int LOCK_NAMESPACE = 0x524C4D54;

  /** The retry hint of a denial for unavailable limit state. */
  static final Duration UNAVAILABLE_RETRY = Duration.ofMinutes(1);

  private static final Logger LOG = LoggerFactory.getLogger(PostgresRateLimiter.class);

  private static final RowMapper<Event> EVENT =
      (rs, i) ->
          new Event(
              rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
              rs.getBoolean("consumes_allowance"));

  private final NamedParameterJdbcOperations jdbc;
  private final RateLimitKeys keys;
  private final Clock clock;
  private final AtomicBoolean missingKeyLogged = new AtomicBoolean();

  public PostgresRateLimiter(NamedParameterJdbcOperations jdbc, RateLimitKeys keys, Clock clock) {
    this.jdbc = jdbc;
    this.keys = keys;
    this.clock = clock;
  }

  /**
   * Decides an attempt of {@code subject} under {@code policy} and, when it is allowed, records it
   * as consuming allowance, atomically and in the caller's transaction (MANDATORY propagation).
   * Acceptance is the commit of that transaction; a rollback counts nothing. A denied attempt
   * records nothing.
   */
  // TRACE: US-S2-F12-011 AC-S2-F12-011-01 AC-S2-F12-011-02 AC-S2-F12-011-03 AC-S2-F12-011-04
  // TRACE: US-S2-F12-011 AC-S2-F12-011-05
  @Override
  public RateLimitDecision acquire(RateLimitPolicy policy, RateLimitSubject subject) {
    requireTransaction();
    Optional<String> digest = digest(subject);
    if (digest.isEmpty()) {
      return unavailable(now());
    }
    // The connection of the caller's transaction; the limiter's own statements use it too.
    return jdbc.getJdbcOperations()
        .execute(
            (ConnectionCallback<RateLimitDecision>)
                connection -> inSavepoint(connection, policy, digest.get()));
  }

  private RateLimitDecision inSavepoint(
      Connection connection, RateLimitPolicy policy, String digest) {
    Savepoint savepoint;
    try {
      savepoint = connection.setSavepoint();
    } catch (SQLException failure) {
      return unavailable(policy, now(), failure);
    }
    try {
      RateLimitDecision decision = decide(policy, digest);
      connection.releaseSavepoint(savepoint);
      return decision;
    } catch (DataAccessException | SQLException failure) {
      rollbackTo(connection, savepoint);
      return unavailable(policy, now(), failure);
    }
  }

  /**
   * Records an event that starts the cooldown of {@code subject} under {@code policy} without
   * consuming allowance, such as the initial email of a new staff account (AC-S2-F12-011-04). In
   * the caller's transaction (MANDATORY); a failure propagates and rolls that transaction back.
   */
  // TRACE: US-S2-F12-011 AC-S2-F12-011-04
  @Override
  public void recordCooldown(RateLimitPolicy policy, RateLimitSubject subject) {
    requireTransaction();
    String digest =
        digest(subject)
            .orElseThrow(() -> new IllegalStateException(RateLimitKeys.SETTING + " is not set"));
    Instant now = lockAndClean(policy, digest);
    insert(policy, digest, now, false);
  }

  private RateLimitDecision decide(RateLimitPolicy policy, String digest) {
    Instant now = lockAndClean(policy, digest);
    List<Event> events =
        jdbc.query(
            "SELECT occurred_at, consumes_allowance FROM rate_limit_event"
                + " WHERE policy = :policy AND key_digest = :key ORDER BY occurred_at",
            key(policy, digest),
            EVENT);
    Optional<Instant> retryAt = RateLimitWindow.retryAt(policy, events, now);
    if (retryAt.isPresent()) {
      return new Denied(retryAt.get(), Reason.LIMITED);
    }
    insert(policy, digest, now, true);
    return new RateLimitDecision.Allowed();
  }

  /**
   * The advisory lock of the key, then the deletion of its events beyond the policy horizon. The
   * clock is read only once the lock is held, so a wait for the lock never backdates the decision
   * or the recorded event. Returns that instant.
   */
  private Instant lockAndClean(RateLimitPolicy policy, String digest) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(:namespace, :lock)",
        new MapSqlParameterSource()
            .addValue("namespace", LOCK_NAMESPACE)
            .addValue("lock", lockKey(policy, digest)),
        rs -> {});
    Instant now = now();
    jdbc.update(
        "DELETE FROM rate_limit_event"
            + " WHERE policy = :policy AND key_digest = :key AND occurred_at <= :horizon",
        key(policy, digest).addValue("horizon", utc(now.minus(policy.horizon()))));
    return now;
  }

  private void insert(RateLimitPolicy policy, String digest, Instant now, boolean consumes) {
    jdbc.update(
        "INSERT INTO rate_limit_event (id, policy, key_digest, occurred_at, consumes_allowance)"
            + " VALUES (:id, :policy, :key, :at, :consumes)",
        key(policy, digest)
            .addValue("id", UUID.randomUUID())
            .addValue("at", utc(now))
            .addValue("consumes", consumes));
  }

  private Optional<String> digest(RateLimitSubject subject) {
    Optional<String> digest = keys.digest(subject);
    if (digest.isEmpty() && missingKeyLogged.compareAndSet(false, true)) {
      LOG.warn("{} is not set; every rate-limited attempt is denied", RateLimitKeys.SETTING);
    }
    return digest;
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private static RateLimitDecision unavailable(Instant now) {
    return new Denied(now.plus(UNAVAILABLE_RETRY), Reason.UNAVAILABLE);
  }

  private static RateLimitDecision unavailable(
      RateLimitPolicy policy, Instant now, Exception failure) {
    LOG.warn(
        "Rate limit state unavailable for policy {} ({}, SQL state {}); the attempt is denied",
        policy.name(),
        failure.getClass().getSimpleName(),
        sqlState(failure));
    return unavailable(now);
  }

  /** Undoes the limiter's statements; the caller's earlier work and transaction stay intact. */
  private static void rollbackTo(Connection connection, Savepoint savepoint) {
    try {
      connection.rollback(savepoint);
    } catch (SQLException failure) {
      throw new IllegalStateException(
          "Could not roll back to the rate-limit savepoint (SQL state "
              + failure.getSQLState()
              + ")",
          failure);
    }
  }

  private static MapSqlParameterSource key(RateLimitPolicy policy, String digest) {
    return new MapSqlParameterSource().addValue("policy", policy.name()).addValue("key", digest);
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }

  /** The second advisory key: 32 bits of SHA-256 over the policy and the key digest. */
  static int lockKey(RateLimitPolicy policy, String digest) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest((policy.name() + "\n" + digest).getBytes(StandardCharsets.UTF_8));
      return ByteBuffer.wrap(hash, 0, Integer.BYTES).getInt();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }

  private static String sqlState(Throwable failure) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      if (t instanceof SQLException sql) {
        return sql.getSQLState();
      }
    }
    return "unknown";
  }

  /**
   * MANDATORY propagation, checked here instead of by a proxy: the caller's transaction holds the
   * advisory lock and decides acceptance by committing.
   */
  private static void requireTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalTransactionStateException(
          "The rate limiter runs only inside the caller's transaction");
    }
  }
}
