package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.BeanInitializationException;

/** What startup waits for, and what it reports at once. No test asserts a duration. */
class DatabaseStartupWaitTest {

  private static final long LONGER_THAN_ANY_TEST_MS = 600_000;

  private final DataSource server = mock(DataSource.class);
  private final HikariDataSource pool = new HikariDataSource();

  @AfterEach
  void closePool() {
    pool.close();
  }

  // Refused or timed out, out of connections, starting up.
  @ParameterizedTest
  @ValueSource(strings = {"08001", "53300", "57P03"})
  void aDatabaseThatIsNotUpYetIsTriedAgain(String sqlState) throws Exception {
    Connection connection = mock(Connection.class);
    when(server.getConnection()).thenThrow(failure(sqlState)).thenReturn(connection);

    start(LONGER_THAN_ANY_TEST_MS);

    assertThat(pool.getHikariPoolMXBean().getTotalConnections()).isPositive();
  }

  // Wrong password, not allowed by pg_hba.conf, no such database, no CONNECT privilege, no state.
  @ParameterizedTest
  @ValueSource(strings = {"28P01", "28000", "3D000", "42501", ""})
  void anErrorThatWaitingDoesNotFixStopsStartupAfterOneAttempt(String sqlState) throws Exception {
    when(server.getConnection()).thenThrow(failure(sqlState.isEmpty() ? null : sqlState));

    assertThatThrownBy(() -> start(LONGER_THAN_ANY_TEST_MS))
        .isInstanceOf(BeanInitializationException.class)
        .hasMessageContaining("Cannot connect to the database: the server's reason");
    verify(server, times(1)).getConnection();
  }

  @Test
  void startupFailsWithTheLastReasonWhenTheLimitPasses() throws Exception {
    when(server.getConnection()).thenThrow(failure("08001"));

    assertThatThrownBy(() -> start(2))
        .isInstanceOf(BeanInitializationException.class)
        .hasMessageContaining("the server's reason")
        .hasCauseInstanceOf(SQLException.class);
  }

  /** The shutdown hook interrupts the waiting thread. */
  @Test
  void anInterruptEndsTheWait() throws Exception {
    CountDownLatch secondAttempt = new CountDownLatch(2);
    when(server.getConnection())
        .thenAnswer(call -> {
          secondAttempt.countDown();
          throw failure("08001");
        });
    AtomicReference<Throwable> outcome = new AtomicReference<>();
    Thread startup = new Thread(() -> start(LONGER_THAN_ANY_TEST_MS));
    startup.setUncaughtExceptionHandler((thread, e) -> outcome.set(e));
    startup.start();
    assertThat(secondAttempt.await(30, TimeUnit.SECONDS)).isTrue();

    startup.interrupt();
    startup.join(TimeUnit.SECONDS.toMillis(30));

    assertThat(startup.isAlive()).isFalse();
    assertThat(outcome.get()).isInstanceOf(BeanInitializationException.class);
  }

  /** Hikari's own default: the pool still starts with its first user. */
  @Test
  void withoutALimitThePoolIsNotTouched() {
    pool.setDataSource(server);

    new DatabaseStartupWait().postProcessAfterInitialization(pool, "dataSource");

    verifyNoInteractions(server);
  }

  private void start(long limitMs) {
    pool.setDataSource(server);
    pool.setInitializationFailTimeout(limitMs);
    new DatabaseStartupWait().postProcessAfterInitialization(pool, "dataSource");
  }

  private static SQLException failure(String sqlState) {
    return new SQLException("the server's reason", sqlState);
  }
}
