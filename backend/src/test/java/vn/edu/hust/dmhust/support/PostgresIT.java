package vn.edu.hust.dmhust.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base class for integration tests against a real PostgreSQL 17 (never H2).
 *
 * <p>The container is shared by all subclasses ({@link SharedPostgres}). If Docker is unavailable
 * it fails to start and every subclass fails; nothing here catches or skips that
 * (AC-S1-F01-001-05).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
public abstract class PostgresIT {

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("DB_URL", SharedPostgres.CONTAINER::getJdbcUrl);
    registry.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    registry.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }
}
