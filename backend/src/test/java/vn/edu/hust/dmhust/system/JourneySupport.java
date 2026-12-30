package vn.edu.hust.dmhust.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceJobs;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceHandler;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.InitialRankingJob;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageQueueCalculationHandler;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.application.notice.NoticeFeedJobs;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * The system-test step log, route check, job triggers and clock of S3-F22 (research R-01 to R-03;
 * tasks T004, T006).
 *
 * <ul>
 *   <li><b>Step log.</b> Every case of the catalogue ({@code contracts/system-test-catalogue.md})
 *       that a system test reaches is written to {@code target/system-test/steps.json} as a JSON
 *       array of objects with {@code case_id}, {@code step}, {@code outcome} ({@code PASS} or
 *       {@code BLOCKED}), {@code missing} and {@code depends_on}. The file is rewritten whole,
 *       through a temporary file and a move, after every entry, so a reader never sees half a file;
 *       entries of every test class of the JVM accumulate in it, and the first entry of a JVM
 *       starts a new file. A case that a test reaches more than once keeps its last entry.
 *   <li><b>Route check.</b> A step names the routes it needs as method and path pattern; they are
 *       looked up in the running application's {@link RequestMappingHandlerMapping}. When one is
 *       missing, the case and every case that depends on it, directly or not, are logged BLOCKED
 *       with the missing routes named, and the test is aborted through {@link Assumptions}, so
 *       JUnit reports it SKIPPED and never passed (AC-S3-F22-001-07; constitution §VIII). A BLOCKED
 *       case can never be logged PASS afterwards.
 *   <li><b>Jobs.</b> A step done by a scheduled job is triggered through that job's own public run
 *       or poll method on a job object built from the application's beans (research R-02). The
 *       {@code test} profile switches the jobs' scheduling off, so no timer runs them behind the
 *       test's back. A staff or student action is never done by a job or handler call.
 *   <li><b>Clock.</b> The system tests' {@link JourneyClock} moves to a Vietnam local time.
 * </ul>
 */
public final class JourneySupport {

  /** Business time zone ({@code dms.business-timezone}). */
  public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

  /** Default location of the step log, relative to {@code backend/}. */
  public static final Path DEFAULT_LOG = Path.of("target", "system-test", "steps.json");

  /** A step outcome; JUnit's SKIPPED plus a BLOCKED entry here is reported as BLOCKED. */
  public enum Outcome {
    PASS,
    BLOCKED
  }

  /** A system case of the catalogue and the cases it depends on. */
  public record Case(String id, String step, List<String> dependsOn) {
    public Case {
      dependsOn = List.copyOf(dependsOn);
    }
  }

  /** A route as an HTTP method and a path pattern; variable names do not matter. */
  public record Route(String method, String pattern) {
    public Route {
      Objects.requireNonNull(method, "method");
      Objects.requireNonNull(pattern, "pattern");
    }

    @Override
    public String toString() {
      return method + " " + pattern;
    }
  }

  // Catalogue part (a), contracts/system-test-catalogue.md -------------------------------------

  public static final String TC_01 = "TC-S3-F22-001-01";
  public static final String TC_02 = "TC-S3-F22-001-02";
  public static final String TC_03 = "TC-S3-F22-001-03";
  public static final String TC_04 = "TC-S3-F22-001-04";
  public static final String TC_05 = "TC-S3-F22-001-05";
  public static final String TC_06 = "TC-S3-F22-001-06";
  public static final String TC_07 = "TC-S3-F22-001-07";
  public static final String TC_08 = "TC-S3-F22-001-08";
  public static final String TC_11 = "TC-S3-F22-001-11";
  public static final String TC_12 = "TC-S3-F22-001-12";
  public static final String TC_13 = "TC-S3-F22-001-13";
  public static final String TC_21 = "TC-S3-F22-001-21";
  public static final String TC_22 = "TC-S3-F22-001-22";
  public static final String TC_23 = "TC-S3-F22-001-23";
  public static final String TC_24 = "TC-S3-F22-001-24";

  /** The catalogue's system cases with their "Depends on" column. */
  public static final Map<String, Case> CATALOGUE = catalogue();

  private static Map<String, Case> catalogue() {
    Map<String, Case> cases = new LinkedHashMap<>();
    put(cases, TC_01, "J1.1 register, sign in, submit profile with evidence");
    put(cases, TC_02, "J1.2 Accommodation Staff approves the profile", TC_01);
    put(cases, TC_03, "J1.3 publish intake; student submits an application", TC_02);
    put(cases, TC_04, "J1.4 approve; ranking job; allocation under the cutoff", TC_03);
    put(cases, TC_05, "J1.5 check-in", TC_04);
    put(cases, TC_06, "J1.6 readings, month-end prepare and issue; one invoice", TC_05);
    put(cases, TC_07, "J1.7 student reads own invoice, submits a claim", TC_06);
    put(cases, TC_08, "J1.8 Finance confirms receipt; posted balance 0", TC_07);
    put(cases, TC_11, "J2.1 invoice issued; checkout; capacity released", TC_05, TC_06);
    put(cases, TC_12, "J2.2 clearance not cleared with positive debt and a pending claim", TC_11);
    put(cases, TC_13, "J2.3 cleared after confirmed receipt", TC_12);
    put(cases, TC_21, "One notice per in-scope outcome for S; none for T", TC_03, TC_04, TC_05);
    put(cases, TC_22, "T refused on S's records at each step", TC_01, TC_03, TC_04, TC_05);
    put(
        cases,
        TC_23,
        "Invoice total equals the hand-computed table; balance 0 after receipt",
        TC_06,
        TC_08);
    put(cases, TC_24, "Two concurrent allocations for the last bed: one assignment");
    return java.util.Collections.unmodifiableMap(cases);
  }

  private static void put(Map<String, Case> cases, String id, String step, String... dependsOn) {
    cases.put(id, new Case(id, step, List.of(dependsOn)));
  }

  // Shared state of the JVM's default log --------------------------------------------------------

  private static final StepLog SHARED = new StepLog(DEFAULT_LOG, CATALOGUE);

  /** The log every system IT of this JVM writes to. */
  public static StepLog sharedLog() {
    return SHARED;
  }

  private final StepLog log;
  private final RequestMappingHandlerMapping mappings;
  private final JourneyClock clock;
  private final Jobs jobs;

  public JourneySupport(
      StepLog log, RequestMappingHandlerMapping mappings, JourneyClock clock, Jobs jobs) {
    this.log = Objects.requireNonNull(log, "log");
    this.mappings = Objects.requireNonNull(mappings, "mappings");
    this.clock = clock;
    this.jobs = jobs;
  }

  public StepLog log() {
    return log;
  }

  // Route check ---------------------------------------------------------------------------------

  /** Whether the running application maps {@code route}. */
  public boolean routeExists(Route route) {
    String wanted = normalise(route.pattern());
    for (Map.Entry<RequestMappingInfo, HandlerMethod> entry :
        mappings.getHandlerMethods().entrySet()) {
      RequestMappingInfo info = entry.getKey();
      Set<org.springframework.web.bind.annotation.RequestMethod> methods =
          info.getMethodsCondition().getMethods();
      boolean methodMatches =
          methods.isEmpty() || methods.stream().anyMatch(m -> m.name().equals(route.method()));
      if (methodMatches
          && info.getPatternValues().stream()
              .map(JourneySupport::normalise)
              .anyMatch(wanted::equals)) {
        return true;
      }
    }
    return false;
  }

  /** A path pattern with every variable name replaced by {@code {}}. */
  static String normalise(String pattern) {
    return pattern.replaceAll("\\{[^}]*}", "{}");
  }

  /** The routes of {@code routes} the application does not map, in order. */
  public List<Route> missing(Route... routes) {
    List<Route> missing = new ArrayList<>();
    for (Route route : routes) {
      if (!routeExists(route)) {
        missing.add(route);
      }
    }
    return missing;
  }

  /**
   * Continues when {@code present}; otherwise logs {@code caseId} and its dependants BLOCKED with
   * {@code item} named as missing and aborts the test (JUnit SKIPPED). For a dependency that is not
   * a route, such as a producer a scheduled job reads (AC-S3-F22-001-07: "route or job").
   */
  public void requirePresent(String caseId, boolean present, String item) {
    if (!present) {
      log.block(caseId, List.of(item));
      Assumptions.abort("BLOCKED " + caseId + ": missing " + item + "; dependants logged BLOCKED");
    }
  }

  /**
   * Continues when {@code caseId}'s prerequisites are not blocked and every route exists; otherwise
   * logs the case and its dependants BLOCKED and aborts the test (JUnit SKIPPED).
   */
  public void requireRoutes(String caseId, Route... routes) {
    requireNotBlocked(caseId);
    List<Route> missing = missing(routes);
    if (!missing.isEmpty()) {
      List<String> named = missing.stream().map(Route::toString).toList();
      log.block(caseId, named);
      Assumptions.abort(
          "BLOCKED " + caseId + ": missing route(s) " + named + "; dependants logged BLOCKED");
    }
  }

  /**
   * Aborts the test when a prerequisite of {@code caseId} is BLOCKED (the case is logged BLOCKED
   * too) or has not passed in this JVM (then nothing is logged: the case did not run).
   */
  public void requireNotBlocked(String caseId) {
    Case c = log.caseOf(caseId);
    for (String dependency : c.dependsOn()) {
      if (log.isBlocked(dependency)) {
        if (!log.isBlocked(caseId)) {
          log.block(caseId, log.missingOf(dependency));
        }
        Assumptions.abort("BLOCKED " + caseId + ": depends on BLOCKED " + dependency);
      }
    }
  }

  /** Aborts, without a log entry, when a prerequisite of {@code caseId} has not passed. */
  public void requirePassed(String caseId, String... prerequisites) {
    for (String prerequisite : prerequisites) {
      if (log.isBlocked(prerequisite)) {
        log.block(caseId, log.missingOf(prerequisite));
        Assumptions.abort("BLOCKED " + caseId + ": depends on BLOCKED " + prerequisite);
      }
      Assumptions.assumeTrue(
          log.isPassed(prerequisite),
          "NOT RUN " + caseId + ": prerequisite " + prerequisite + " did not pass");
    }
  }

  /** Logs {@code caseId} PASS; call it after the case's last assertion. */
  public void pass(String caseId) {
    log.pass(caseId);
  }

  // Jobs ------------------------------------------------------------------------------------------

  /** Runs {@link InitialRankingJob#run()} once. */
  public void runInitialRanking() {
    requireJobs().ranking().run();
  }

  /** Runs every poll method of {@link NoticeFeedJobs} once (applications, residency, finance). */
  public void pollNoticeFeeds() {
    NoticeFeedJobs feeds = requireJobs().noticeFeeds();
    feeds.pollApplications();
    feeds.pollResidency();
    feeds.pollFinance();
  }

  /** Runs {@link ClearanceJobs#pollFinance()} and {@link ClearanceJobs#sweepPending()} once. */
  public void runClearanceJobs() {
    ClearanceJobs clearance = requireJobs().clearance();
    clearance.pollFinance();
    clearance.sweepPending();
  }

  private Jobs requireJobs() {
    if (jobs == null) {
      throw new IllegalStateException("no job beans were given to this JourneySupport");
    }
    return jobs;
  }

  /**
   * The application's beans that the scheduled jobs wrap. The jobs themselves are built here with
   * their public constructors, because the {@code test} profile leaves their scheduled beans out.
   */
  public static final class Jobs {

    private final ManageQueueCalculationHandler calculations;
    private final ManageNoticeHandler notices;
    private final ManageClearanceHandler clearances;
    private final SingleRunJobs singleRun;
    private final ListableBeanFactory beans;
    private final boolean financeFeed;

    public Jobs(
        ManageQueueCalculationHandler calculations,
        ManageNoticeHandler notices,
        ManageClearanceHandler clearances,
        SingleRunJobs singleRun,
        ListableBeanFactory beans,
        boolean financeFeed) {
      this.calculations = calculations;
      this.notices = notices;
      this.clearances = clearances;
      this.singleRun = singleRun;
      this.beans = beans;
      this.financeFeed = financeFeed;
    }

    InitialRankingJob ranking() {
      return new InitialRankingJob(calculations, singleRun);
    }

    NoticeFeedJobs noticeFeeds() {
      return new NoticeFeedJobs(notices, singleRun, beans, financeFeed);
    }

    ClearanceJobs clearance() {
      if (clearances == null) {
        throw new IllegalStateException("no ManageClearanceHandler in this context");
      }
      return new ClearanceJobs(clearances, singleRun);
    }
  }

  // Clock -----------------------------------------------------------------------------------------

  /** A Vietnam local time as an instant. */
  public static Instant vietnam(LocalDateTime local) {
    return local.atZone(VIETNAM).toInstant();
  }

  /** Moves the application clock to {@code local}, Vietnam time; it never moves backwards. */
  public Instant moveClockTo(LocalDateTime local) {
    if (clock == null) {
      throw new IllegalStateException("the test profile gave no JourneyClock");
    }
    Instant to = vietnam(local);
    if (to.isBefore(clock.instant())) {
      throw new IllegalStateException("the clock would move backwards to " + to);
    }
    clock.set(to);
    return to;
  }

  // Step log ------------------------------------------------------------------------------------

  /** The step log: one entry per case, rewritten whole on every change. */
  public static final class StepLog {

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final Path file;
    private final Map<String, Case> catalogue;
    private final Map<String, ObjectNode> entries = new LinkedHashMap<>();
    private final Set<String> blocked = new LinkedHashSet<>();
    private final Map<String, List<String>> missing = new LinkedHashMap<>();
    private final Set<String> passed = new LinkedHashSet<>();
    private boolean started;

    public StepLog(Path file, Map<String, Case> catalogue) {
      this.file = Objects.requireNonNull(file, "file");
      this.catalogue = new LinkedHashMap<>(catalogue);
    }

    public Path file() {
      return file;
    }

    public synchronized Case caseOf(String caseId) {
      Case c = catalogue.get(caseId);
      if (c == null) {
        throw new IllegalArgumentException("not a catalogue case: " + caseId);
      }
      return c;
    }

    public synchronized boolean isBlocked(String caseId) {
      return blocked.contains(caseId);
    }

    public synchronized boolean isPassed(String caseId) {
      return passed.contains(caseId);
    }

    synchronized List<String> missingOf(String caseId) {
      return missing.getOrDefault(caseId, List.of());
    }

    /** Logs {@code caseId} PASS; a BLOCKED case refuses, so a skip is never turned into a pass. */
    public synchronized void pass(String caseId) {
      Case c = caseOf(caseId);
      if (blocked.contains(caseId)) {
        throw new IllegalStateException(caseId + " is BLOCKED and can never be logged PASS");
      }
      passed.add(caseId);
      write(c, Outcome.PASS, List.of());
    }

    /** Logs {@code caseId} and every case depending on it, directly or not, BLOCKED. */
    public synchronized void block(String caseId, Collection<String> missingItems) {
      List<String> items = List.copyOf(missingItems);
      for (String id : withDependants(caseId)) {
        Case c = caseOf(id);
        passed.remove(id);
        blocked.add(id);
        missing.put(id, items);
        write(c, Outcome.BLOCKED, items);
      }
    }

    /** {@code caseId} and its transitive dependants, in catalogue order after it. */
    public synchronized List<String> withDependants(String caseId) {
      caseOf(caseId);
      Set<String> found = new LinkedHashSet<>();
      found.add(caseId);
      boolean grew = true;
      while (grew) {
        grew = false;
        for (Case c : catalogue.values()) {
          if (!found.contains(c.id()) && c.dependsOn().stream().anyMatch(found::contains)) {
            found.add(c.id());
            grew = true;
          }
        }
      }
      return List.copyOf(found);
    }

    private void write(Case c, Outcome outcome, List<String> missingItems) {
      ObjectNode entry = JSON.createObjectNode();
      entry.put("case_id", c.id());
      entry.put("step", c.step());
      entry.put("outcome", outcome.name());
      ArrayNode missingNode = entry.putArray("missing");
      missingItems.forEach(missingNode::add);
      ArrayNode dependsNode = entry.putArray("depends_on");
      c.dependsOn().forEach(dependsNode::add);
      entry.put("recorded_at", Instant.now().toString());
      entries.put(c.id(), entry);
      flush();
    }

    private void flush() {
      try {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        if (!started) {
          Files.deleteIfExists(file);
          started = true;
        }
        ArrayNode all = JSON.createArrayNode();
        entries.values().forEach(all::add);
        Path temp = Files.createTempFile(dir, "steps", ".json.tmp");
        Files.writeString(
            temp,
            JSON.writerWithDefaultPrettyPrinter().writeValueAsString(all),
            StandardCharsets.UTF_8);
        replace(temp);
      } catch (IOException e) {
        throw new UncheckedIOException("step log not written: " + file, e);
      }
    }

    /**
     * Moves {@code temp} over the log. On Windows a reader (an indexer, a virus scanner, the report
     * tool) may hold the target for a moment and the move is denied; it is tried again for up to
     * about two seconds.
     */
    private void replace(Path temp) throws IOException {
      for (int attempt = 1; ; attempt++) {
        try {
          try {
            Files.move(
                temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
          } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
          }
          return;
        } catch (AccessDeniedException e) {
          if (attempt >= 20) {
            Files.deleteIfExists(temp);
            throw e;
          }
          try {
            Thread.sleep(100);
          } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw e;
          }
        }
      }
    }
  }
}
