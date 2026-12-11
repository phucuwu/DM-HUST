package vn.edu.hust.dmhust.modules.accommodation.support;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * Base of the S2-F14 integration tests: a real PostgreSQL 17, MockMvc, and a {@link SettableClock}
 * set to {@link #NOW} before each test. Every accommodation IT shares this one Spring context.
 */
@AutoConfigureMockMvc
@Import(SettableClock.Config.class)
public abstract class AccommodationIT extends PostgresIT {

  /** 12:00 in Hanoi on 2027-01-10. */
  public static final Instant NOW = Instant.parse("2027-01-10T05:00:00Z");

  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected SettableClock clock;

  protected AccommodationFixtures fixtures;

  @BeforeEach
  void accommodationSetUp() {
    clock.set(NOW);
    fixtures = new AccommodationFixtures(jdbc);
  }

  @AfterEach
  void accommodationTearDown() {
    SecurityContextHolder.clearContext();
  }

  /** Runs {@code action} as the signed-in Student {@code account} on this thread. */
  protected static <T> T asStudent(UUID account, Supplier<T> action) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new DmsAuthentication(
                new CurrentAccount(
                    account, UUID.randomUUID(), Classification.STUDENT, Set.of(), false)));
    try {
      return action.get();
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
