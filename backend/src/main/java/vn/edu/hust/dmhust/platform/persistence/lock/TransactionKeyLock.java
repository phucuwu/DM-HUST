package vn.edu.hust.dmhust.platform.persistence.lock;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serializes transactions on one (namespace, key) until commit or rollback (contract C-14).
 *
 * <p>Takes the per-student tier of the global lock order (constitution §V): after {@code room},
 * before accommodation rows. A hash collision only serializes two keys; it never breaks
 * correctness. Namespace {@code student-residency} is shared by 2.04 and 2.05.
 *
 * <p>The lock is {@code pg_advisory_xact_lock(bigint)} in the caller's transaction (MANDATORY
 * propagation), so PostgreSQL releases it when that transaction ends, whichever way it ends. The
 * key is the first 8 bytes, big-endian, of SHA-256 over the UTF-8 namespace, a {@code 0x00}
 * separator and the 16 bytes of the UUID. The single {@code bigint} key space never overlaps the
 * two-integer keys of the rate limiter. A wait beyond {@code lock_timeout} fails the statement and
 * so the whole caller transaction, which the web layer answers with {@code 409 CONCURRENT_RETRY}.
 */
@Component
public class TransactionKeyLock {

  private final JdbcOperations jdbc;

  public TransactionKeyLock(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Waits for and takes the lock of {@code (namespace, id)} in the caller's transaction.
   *
   * @throws org.springframework.transaction.IllegalTransactionStateException when no transaction is
   *     active
   * @throws NullPointerException when {@code namespace} or {@code id} is null
   * @throws IllegalArgumentException when {@code namespace} is blank
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void lock(String namespace, UUID id) {
    long key = key(namespace, id);
    jdbc.query("SELECT pg_advisory_xact_lock(?)", rs -> {}, key);
  }

  /** The advisory key of {@code (namespace, id)}; see the class description. */
  static long key(String namespace, UUID id) {
    Objects.requireNonNull(namespace, "namespace");
    Objects.requireNonNull(id, "id");
    if (namespace.isBlank()) {
      throw new IllegalArgumentException("namespace must not be blank");
    }
    MessageDigest sha256;
    try {
      sha256 = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by every Java platform", e);
    }
    sha256.update(namespace.getBytes(StandardCharsets.UTF_8));
    sha256.update((byte) 0);
    sha256.update(
        ByteBuffer.allocate(16)
            .putLong(id.getMostSignificantBits())
            .putLong(id.getLeastSignificantBits())
            .array());
    return ByteBuffer.wrap(sha256.digest(), 0, Long.BYTES).getLong();
  }
}
