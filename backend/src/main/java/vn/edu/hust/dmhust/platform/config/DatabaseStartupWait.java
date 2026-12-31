package vn.edu.hust.dmhust.platform.config;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanInitializationException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.NestedExceptionUtils;

/**
 * Waits at startup for a database that is down, for at most Hikari's {@code
 * initialization-fail-timeout} ({@code DMS_DB_STARTUP_TIMEOUT_MS}).
 *
 * <p>Hikari can wait by itself, but it retries a wrong password as patiently as a restarting
 * server, logs nothing during the first minute, and keeps a SIGTERM waiting until it gives up. So
 * this class makes single attempts instead. It logs why the database is not reachable, and stops at
 * once when the server answers with an error that waiting does not fix or when the JVM shuts down.
 */
// TRACE: US-S1-F01-009 AC-S1-F01-009-02
class DatabaseStartupWait implements BeanPostProcessor {

  private static final Logger LOG = LoggerFactory.getLogger(DatabaseStartupWait.class);
  private static final Duration LOG_INTERVAL = Duration.ofSeconds(10);

  /** Hikari's default: one attempt, then a pause of one second before it reports the failure. */
  private static final long SINGLE_ATTEMPT = 1;

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (bean instanceof HikariDataSource dataSource
        && dataSource.getInitializationFailTimeout() > SINGLE_ATTEMPT) {
      Duration limit = Duration.ofMillis(dataSource.getInitializationFailTimeout());
      dataSource.setInitializationFailTimeout(SINGLE_ATTEMPT);
      startPool(dataSource, limit);
    }
    return bean;
  }

  private static void startPool(HikariDataSource dataSource, Duration limit) {
    SQLException failure = tryToConnect(dataSource);
    if (failure == null) {
      return;
    }
    Thread startup = Thread.currentThread();
    Thread interruptOnShutdown = new Thread(startup::interrupt, "database-wait-shutdown");
    // Throws when the JVM is already shutting down, which ends startup as well.
    Runtime.getRuntime().addShutdownHook(interruptOnShutdown);
    try {
      retry(dataSource, limit, failure);
    } finally {
      try {
        Runtime.getRuntime().removeShutdownHook(interruptOnShutdown);
      } catch (IllegalStateException e) {
        LOG.debug("The JVM is shutting down; the hook has run");
      }
    }
  }

  private static void retry(HikariDataSource dataSource, Duration limit, SQLException first) {
    long start = System.nanoTime();
    Duration nextLog = Duration.ZERO;
    SQLException failure = first;
    while (failure != null) {
      Duration waited = Duration.ofNanos(System.nanoTime() - start);
      if (!waitingMayHelp(failure)
          || waited.compareTo(limit) >= 0
          || Thread.currentThread().isInterrupted()) {
        throw new BeanInitializationException(
            "Cannot connect to the database: " + describe(failure), failure);
      }
      if (waited.compareTo(nextLog) >= 0) {
        LOG.warn(
            "Database not reachable, startup waits up to {} s more: {}",
            limit.minus(waited).toSeconds(),
            describe(failure));
        nextLog = waited.plus(LOG_INTERVAL);
      }
      failure = tryToConnect(dataSource);
    }
    LOG.info(
        "Database reachable after {} s", Duration.ofNanos(System.nanoTime() - start).toSeconds());
  }

  /** Starts the pool, which keeps the connection. Returns the failure, or null on success. */
  private static SQLException tryToConnect(HikariDataSource dataSource) {
    try (Connection connection = dataSource.getConnection()) {
      return null;
    } catch (SQLException e) {
      return e;
    }
  }

  /**
   * SQLSTATE class 08 is no connection (refused, timed out, unknown host), 53 is a server out of
   * connections or memory, and 57 is a server that starts, stops or recovers. Any other answer,
   * such as a wrong password (28) or a missing database (3D), needs a person.
   */
  private static boolean waitingMayHelp(SQLException failure) {
    String state = failure.getSQLState();
    return state != null
        && (state.startsWith("08") || state.startsWith("53") || state.startsWith("57"));
  }

  /** The driver's message, plus the root cause that it leaves out for an unknown host. */
  private static String describe(SQLException failure) {
    Throwable root = NestedExceptionUtils.getMostSpecificCause(failure);
    return root == failure ? failure.getMessage() : failure.getMessage() + " (" + root + ")";
  }
}
