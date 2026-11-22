package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password hashing (research B1, B3): Argon2id behind a delegating encoder with an {@code {argon2}}
 * prefix, so the algorithm can change later without a migration. Parameters may be raised, never
 * lowered below the OWASP minimum (m = 19 MiB, t = 2, p = 1; research B13). Spring's own Argon2
 * defaults (16 MiB) are below it and are not used.
 *
 * <p>{@link #matchesDummy} runs one full verification against a hash of a random secret, so an
 * unknown email costs the same time as a wrong password (BQ-27d).
 *
 * <p>At most {@code maxConcurrent} hash computations run at once; others wait their turn, first
 * come first served. Argon2id is memory-hard, so running more of them than there are processor
 * cores only makes each one slower (SC-004); the bound also keeps a flood of sign-in attempts from
 * exhausting the CPU and memory. The parameters themselves are unchanged.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-06
public final class PasswordHasher
    implements vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing {

  public static final int MIN_MEMORY_KIB = 19_456;
  public static final int MIN_ITERATIONS = 2;
  public static final int MIN_PARALLELISM = 1;
  static final int SALT_BYTES = 16;
  static final int HASH_BYTES = 32;

  private final PasswordEncoder encoder;
  private final String dummyHash;
  private final Semaphore slots;

  // TRACE: US-S1-F02-011 AC-S1-F02-011-06
  public PasswordHasher(int memoryKib, int iterations, int parallelism) {
    this(memoryKib, iterations, parallelism, Runtime.getRuntime().availableProcessors());
  }

  public PasswordHasher(int memoryKib, int iterations, int parallelism, int maxConcurrent) {
    if (memoryKib < MIN_MEMORY_KIB
        || iterations < MIN_ITERATIONS
        || parallelism < MIN_PARALLELISM) {
      throw new IllegalStateException(
          "Argon2id parameters are below the OWASP minimum (m=19456 KiB, t=2, p=1).");
    }
    Argon2PasswordEncoder argon2 =
        new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, parallelism, memoryKib, iterations);
    this.encoder = new DelegatingPasswordEncoder("argon2", Map.of("argon2", argon2));
    byte[] secret = new byte[32];
    new SecureRandom().nextBytes(secret);
    this.dummyHash = encoder.encode(Base64.getEncoder().encodeToString(secret));
    this.slots = new Semaphore(Math.max(1, maxConcurrent), true);
  }

  public String hash(String rawPassword) {
    return bounded(() -> encoder.encode(rawPassword));
  }

  public boolean matches(String rawPassword, String storedHash) {
    return bounded(() -> encoder.matches(rawPassword, storedHash));
  }

  /** Spends one verification, as for a real account, and always answers {@code false}. */
  public boolean matchesDummy(String rawPassword) {
    bounded(() -> encoder.matches(rawPassword, dummyHash));
    return false;
  }

  private <T> T bounded(Supplier<T> computation) {
    slots.acquireUninterruptibly();
    try {
      return computation.get();
    } finally {
      slots.release();
    }
  }
}
