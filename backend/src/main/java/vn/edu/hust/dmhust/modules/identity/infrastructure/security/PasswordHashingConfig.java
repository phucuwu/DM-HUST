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

  @Bean
  PasswordHasher passwordHasher(
      @Value("${dms.password.argon2.memory-kib:" + PasswordHasher.MIN_MEMORY_KIB + "}")
          int memoryKib,
      @Value("${dms.password.argon2.iterations:" + PasswordHasher.MIN_ITERATIONS + "}")
          int iterations,
      @Value("${dms.password.argon2.parallelism:" + PasswordHasher.MIN_PARALLELISM + "}")
          int parallelism,
      @Value("${dms.password.max-concurrent-hashes:0}") int maxConcurrent) {
    // 0 means one per available processor.
    int slots = maxConcurrent > 0 ? maxConcurrent : Runtime.getRuntime().availableProcessors();
    return new PasswordHasher(memoryKib, iterations, parallelism, slots);
  }

  /** The hasher with the minimum parameters, for code and tests outside a Spring context. */
  public static PasswordHasher defaultHasher() {
    return new PasswordHasher(
        PasswordHasher.MIN_MEMORY_KIB,
        PasswordHasher.MIN_ITERATIONS,
        PasswordHasher.MIN_PARALLELISM);
  }
}
