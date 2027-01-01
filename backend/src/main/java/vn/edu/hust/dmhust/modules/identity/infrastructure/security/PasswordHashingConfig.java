package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The password hasher bean (research B1). The Argon2id parameters are configurable upwards; the
 * hasher refuses values below the OWASP minimum, so a misconfiguration stops startup.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-06
@Configuration(proxyBeanMethods = false)
public class PasswordHashingConfig {

  /**
   * By default, the hashes that run at once fill at most this fraction (1/n) of the heap. The
   * memory of a finished hash stays in use until the next collection, so they need far more room
   * than they fill: on a 1 GB heap, 2 at once were faster than 8 even with 4 processors.
   */
  private static final int HEAP_FRACTION = 16;

  @Bean
  PasswordHasher passwordHasher(
      @Value("${dms.password.argon2.memory-kib:" + PasswordHasher.MIN_MEMORY_KIB + "}")
          int memoryKib,
      @Value("${dms.password.argon2.iterations:" + PasswordHasher.MIN_ITERATIONS + "}")
          int iterations,
      @Value("${dms.password.argon2.parallelism:" + PasswordHasher.MIN_PARALLELISM + "}")
          int parallelism,
      @Value("${dms.password.max-concurrent-hashes:0}") int maxConcurrent) {
    Runtime runtime = Runtime.getRuntime();
    int slots =
        maxConcurrent > 0
            ? maxConcurrent
            : defaultSlots(runtime.availableProcessors(), runtime.maxMemory(), memoryKib);
    return new PasswordHasher(memoryKib, iterations, parallelism, slots);
  }

  /**
   * One hash per processor, but no more than fit in {@code 1 / HEAP_FRACTION} of the heap, and at
   * least one. The processor count alone is not enough: a container limited by CPU shares still
   * shows every processor of its host, so a small one would run far more hashes at once than its
   * CPU and heap can carry.
   */
  static int defaultSlots(int processors, long maxHeapBytes, int memoryKib) {
    long fitting = maxHeapBytes / HEAP_FRACTION / (memoryKib * 1024L);
    return (int) Math.max(1, Math.min(processors, fitting));
  }

  /** The hasher with the minimum parameters, for code and tests outside a Spring context. */
  public static PasswordHasher defaultHasher() {
    return new PasswordHasher(
        PasswordHasher.MIN_MEMORY_KIB,
        PasswordHasher.MIN_ITERATIONS,
        PasswordHasher.MIN_PARALLELISM);
  }
}
