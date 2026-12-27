import com.sun.management.OperatingSystemMXBean;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;
import java.util.function.IntSupplier;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.application.reminder.ManageReminderHandler;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.IdentityFixtures;

/** Standalone test-classpath launcher. Only the parent process can request measurements. */
public class BenchmarkServer {
  private static final ObjectMapper JSON = new ObjectMapper();

  public static void main(String[] args) throws Exception {
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    try (var db = new PostgreSQLContainer("postgres:17")
        .withCommand("postgres", "-c", "shared_preload_libraries=pg_stat_statements")) {
      db.start();
      var props = new HashMap<>(Map.of(
          "DB_URL", db.getJdbcUrl(),
          "DB_USERNAME", db.getUsername(),
          "DB_PASSWORD", db.getPassword(),
          "server.address", "127.0.0.1",
          "dms.cookie.secure", "false",
          "dms.occupancy.synthetic", "true",
          "spring.liquibase.change-log", "classpath:db/changelog/db.changelog-master.xml",
          "logging.level.root", "WARN"));
      for (String api : new String[] {"meter-read", "reference", "adjustment-read"}) {
        props.put("dms.finance." + api + "-api.enabled", "true");
      }
      long start = System.nanoTime();
      try (var app = AppRunner.startWeb(props, "test")) {
        double startupMs = (System.nanoTime() - start) / 1e6;
        var jdbc = app.getBean(JdbcTemplate.class);
        jdbc.execute("CREATE EXTENSION pg_stat_statements");
        jdbc.execute(Files.readString(Path.of("dev/occupancy/fixture.sql")));
        var fixtures = new IdentityFixtures(jdbc);
        String password = System.getenv("BENCH_PASSWORD");
        var manager = fixtures.staff("manager@example.test", password, false, RoleCode.HOUSING_MANAGER);
        var staff = fixtures.staff("staff@example.test", password, false, RoleCode.ACCOMMODATION_STAFF);
        fixtures.staff("finance@example.test", password, false, RoleCode.FINANCE_STAFF);
        fixtures.staff("admin@example.test", password, false, RoleCode.SYSTEM_ADMINISTRATOR);
        int users = Integer.parseInt(args[0]);
        int students = Integer.parseInt(args[1]);
        String sql = Files.readString(Path.of("../tools/benchmarks/seed.sql"));
        String hash = app.getBean(PasswordHasher.class).hash(password);
        app.getBean(TransactionTemplate.class).executeWithoutResult(tx -> {
          jdbc.execute("CREATE TEMP TABLE config (students int, users int, hash text, manager uuid,"
              + " staff uuid) ON COMMIT DROP");
          jdbc.update("INSERT INTO config VALUES (?,?,?,?,?)", students, users, hash, manager, staff);
          jdbc.execute(sql);
        });
        jdbc.execute("ANALYZE");
        send(Map.of(
            "port", app.getEnvironment().getProperty("local.server.port"),
            "startupMs", startupMs,
            "java", System.getProperty("java.version"),
            "postgres", jdbc.queryForObject("SHOW server_version", String.class),
            "databaseBytes", jdbc.queryForObject("SELECT pg_database_size(current_database())", Long.class),
            "intake", jdbc.queryForMap("SELECT id, stay_start::text, stay_end::text FROM intake"),
            "accounts", jdbc.queryForList("""
                SELECT s.account_id AS id, a.id AS assignment FROM student s
                JOIN room_assignment a ON a.student_account_id=s.account_id
                ORDER BY s.student_id LIMIT ?
                """, users)));
        var input = new BufferedReader(new InputStreamReader(System.in));
        for (String command; (command = input.readLine()) != null; ) {
          if ("reset".equals(command)) {
            jdbc.execute("SELECT pg_stat_statements_reset()");
            send(jvm());
          } else if ("stats".equals(command)) {
            var jvm = jvm();
            var sqlStats = jdbc.queryForMap("""
                SELECT coalesce(sum(calls), 0) AS statements,
                  coalesce(sum(total_exec_time), 0) AS "sqlMs",
                  coalesce(sum(shared_blks_hit), 0) AS "blockHits",
                  coalesce(sum(shared_blks_read), 0) AS "blockReads",
                  coalesce(sum(temp_blks_written), 0) AS "tempWrites",
                  coalesce(sum(wal_bytes), 0) AS "walBytes"
                FROM pg_stat_statements WHERE dbid=(SELECT oid FROM pg_database
                  WHERE datname=current_database()) AND query NOT LIKE '%pg_stat_statements%'
                """);
            send(Map.of("jvm", jvm, "db", sqlStats));
          } else if ("jobs".equals(command)) {
            send(jobs(app, jdbc));
          } else {
            throw new IllegalArgumentException("Unknown benchmark command");
          }
        }
      }
    }
  }

  // Run after HTTP traffic. Advance only the handlers' date inputs, never the host clock.
  private static Map<String, Object> jobs(ApplicationContext app, JdbcTemplate jdbc) {
    var reminders = app.getBean(ManageReminderHandler.class);
    var notices = app.getBean(ManageNoticeHandler.class);
    var due = jdbc.queryForObject("SELECT min(due_date) FROM finance_invoice", LocalDate.class);
    int invoices = jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class);
    var create = batch(() -> reminders.remind(due.minusDays(3)), invoices);
    var replay = batch(() -> reminders.remind(due.minusDays(3)), 0);
    int count = jdbc.queryForObject("SELECT count(*) FROM notice", Integer.class);
    var cleanup = batch(() -> notices.cleanup(due.plusYears(2), 300), count);
    return Map.of("createReminders", create, "replayReminders", replay, "purgeNotices", cleanup);
  }

  private static Map<String, Number> batch(IntSupplier work, int expected) {
    long start = System.nanoTime();
    int rows = work.getAsInt();
    double elapsedMs = (System.nanoTime() - start) / 1e6;
    if (rows != expected) {
      throw new IllegalStateException("Expected " + expected + " changed rows, got " + rows);
    }
    return Map.of("rows", rows, "elapsedMs", elapsedMs);
  }

  private static Map<String, Number> jvm() {
    var os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    long gcMs = ManagementFactory.getGarbageCollectorMXBeans().stream()
        .mapToLong(gc -> gc.getCollectionTime()).sum();
    return Map.of("cpuMs", os.getProcessCpuTime() / 1e6, "gcMs", gcMs,
        "heapBytes", ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
  }

  private static void send(Object data) {
    System.out.println("BENCH " + JSON.writeValueAsString(data));
  }
}
