package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** AC-S1-F01-009-02: wrong or missing database secrets stop startup without leaking them. */
@ExtendWith(OutputCaptureExtension.class)
class StartupFailureIT {

  private static final String WRONG_PASSWORD = "Wr0ng-Sentinel-Pa55-3f9c";

  @Test
  @Tag("AC-S1-F01-009-02")
  void wrongPasswordStopsStartupWithAConnectionErrorAndNoPasswordInLogs(CapturedOutput output) {
    Map<String, String> props = AppRunner.database(SharedPostgres.freshDatabase());
    props.put("DB_PASSWORD", WRONG_PASSWORD);

    Throwable failure = catchFailure(() -> AppRunner.start(props, "test"));

    assertThat(stackTrace(failure)).contains("password authentication failed");
    assertThat(stackTrace(failure)).doesNotContain(WRONG_PASSWORD);
    assertThat(output.getAll()).doesNotContain(WRONG_PASSWORD);
    // Startup waits only for a database that is down, not for one that refuses the credentials.
    assertThat(output.getAll()).doesNotContain("Database not reachable");
  }

  @Test
  @Tag("AC-S1-F01-009-02")
  void unknownDatabaseStopsStartupWithoutWaiting(CapturedOutput output) {
    Map<String, String> props =
        AppRunner.database(
            SharedPostgres.CONTAINER
                .getJdbcUrl()
                .replace("/" + SharedPostgres.CONTAINER.getDatabaseName(), "/no_such_database"));

    Throwable failure = catchFailure(() -> AppRunner.start(props, "test"));

    assertThat(stackTrace(failure)).contains("database \"no_such_database\" does not exist");
    assertThat(output.getAll()).doesNotContain("Database not reachable");
  }

  @Test
  @Tag("AC-S1-F01-009-02")
  void missingPasswordStopsStartupNamingTheVariable() {
    Map<String, String> props = AppRunner.database(SharedPostgres.freshDatabase());
    props.remove("DB_PASSWORD");

    assertThatThrownBy(() -> AppRunner.start(props, "test")).hasStackTraceContaining("DB_PASSWORD");
  }

  private static Throwable catchFailure(Runnable action) {
    try {
      action.run();
    } catch (RuntimeException e) {
      return e;
    }
    throw new AssertionError("Startup was expected to fail");
  }

  private static String stackTrace(Throwable t) {
    StringWriter out = new StringWriter();
    t.printStackTrace(new PrintWriter(out));
    return out.toString();
  }
}
