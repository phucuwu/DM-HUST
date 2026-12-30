package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ManageTariffHandler;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ManageTariffHandlerIT {
  private static final Instant NOW = Instant.parse("2026-12-12T00:00:00Z");
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

  private record Setup(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      UUID assignment,
      UUID correctionEvidence,
      ManageTariffHandler handler,
      TariffReadRepositoryAdapter rates) {}

  private Setup setup() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var h = new HousingFixtures(jdbc);
    var building = h.building(1);
    var type = h.roomType(1, LocalDate.of(2026, 1, 1));
    var room = h.room(building, "101", type, LocalDate.of(2026, 1, 1));
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    var source = UUID.randomUUID();
    var correctionEvidence = UUID.randomUUID();
    var evidence = new EvidenceWriteRepositoryAdapter(named);
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              source,
              FinanceEvidence.Kind.READING_SOURCE,
              "text/plain",
              "meter source".getBytes(StandardCharsets.UTF_8),
              actor,
              Instant.parse("2026-12-09T00:00:00Z")));
      evidence.store(
          FinanceEvidence.create(
              correctionEvidence,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "future tariff amendment".getBytes(StandardCharsets.UTF_8),
              actor,
              Instant.parse("2026-12-11T00:00:00Z")));
      new MeterWriteRepositoryAdapter(named)
          .insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              assignment,
              new MeterAssignmentPolicy.Assignment(
                  meter, room, Meter.Utility.WATER, Instant.parse("2026-12-01T00:00:00Z"), null),
              source,
              actor,
              Instant.parse("2026-12-10T00:00:00Z"));
    });
    var rates = new TariffReadRepositoryAdapter(named);
    var handler =
        new ManageTariffHandler(
            manager,
            Clock.fixed(NOW, ZoneOffset.UTC),
            VN,
            new RequestWriteRepositoryAdapter(named, JsonMapper.builder().build()),
            new MeterAssignmentReadRepositoryAdapter(named),
            new MeterWriteRepositoryAdapter(named),
            rates,
            new TariffProtectedBasisRepositoryAdapter(named),
            new TariffWriteRepositoryAdapter(named),
            new SourceCorrectionWriteRepositoryAdapter(named),
            JsonMapper.builder().build(),
            entry -> {});
    return new Setup(jdbc, tx, actor, assignment, correctionEvidence, handler, rates);
  }

  private <T> T withActor(Setup f, java.util.function.Supplier<T> work) {
    return f.tx.execute(s -> {
      f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
      return work.get();
    });
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void futureScheduleAmendCancelAndReplayKeepOneRetainedHistory() throws Exception {
    var f = setup();
    var assignmentRevision =
        new MeterAssignmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
            .find(f.assignment)
            .orElseThrow()
            .revision()
            .id()
            .toString();
    var month = LocalDate.of(2027, 1, 1);
    var request = UUID.randomUUID();
    assertThatThrownBy(() ->
            f.handler.schedule(
                f.actor,
                request,
                f.assignment,
                assignmentRevision,
                Meter.Utility.WATER,
                month,
                BigDecimal.TEN))
        .isInstanceOf(IllegalTransactionStateException.class);
    var first =
        withActor(
            f,
            () ->
                f.handler.schedule(
                    f.actor,
                    request,
                    f.assignment,
                    assignmentRevision,
                    Meter.Utility.WATER,
                    month,
                    new BigDecimal("10.000000")));
    var replay =
        withActor(
            f,
            () ->
                f.handler.schedule(
                    f.actor,
                    request,
                    f.assignment,
                    assignmentRevision,
                    Meter.Utility.WATER,
                    month,
                    BigDecimal.TEN));
    assertThat(replay.tariffId()).isEqualTo(first.tariffId());
    assertThat(f.rates.find(first.tariffId()).orElseThrow().price())
        .isEqualByComparingTo(BigDecimal.TEN);
    var origin = UUID.randomUUID();
    var amendRequest = UUID.randomUUID();
    var amended =
        withActor(
            f,
            () ->
                f.handler.amendFuture(
                    f.actor,
                    amendRequest,
                    first.tariffId(),
                    1,
                    origin,
                    false,
                    new BigDecimal("11.000000"),
                    f.correctionEvidence,
                    "Future rate correction"));
    assertThat(amended.rate().revision()).isEqualTo(2);
    assertThat(
            withActor(
                    f,
                    () ->
                        f.handler.amendFuture(
                            f.actor,
                            amendRequest,
                            first.tariffId(),
                            1,
                            origin,
                            false,
                            BigDecimal.valueOf(11),
                            f.correctionEvidence,
                            "Future rate correction"))
                .rate()
                .revision())
        .isEqualTo(2);
    var cancelled =
        withActor(
            f,
            () ->
                f.handler.amendFuture(
                    f.actor,
                    UUID.randomUUID(),
                    first.tariffId(),
                    2,
                    UUID.randomUUID(),
                    true,
                    null,
                    f.correctionEvidence,
                    "Cancel future rate"));
    assertThat(cancelled.rate().cancelled()).isTrue();
    assertThat(cancelled.rate().revision()).isEqualTo(3);
    assertThat(f.rates.effective(f.assignment, Meter.Utility.WATER, YearMonth.of(2027, 1)))
        .isEmpty();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_tariff_revision WHERE tariff_id=?",
                Integer.class,
                first.tariffId()))
        .isEqualTo(3);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE operation LIKE 'TARIFF_%'",
                Integer.class))
        .isEqualTo(3);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  void wrongEvidenceOrStaleAmendmentRollsBackRequestAndOrigin() throws Exception {
    var f = setup();
    var revision =
        new MeterAssignmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
            .find(f.assignment)
            .orElseThrow()
            .revision()
            .id()
            .toString();
    var first =
        withActor(
            f,
            () ->
                f.handler.schedule(
                    f.actor,
                    UUID.randomUUID(),
                    f.assignment,
                    revision,
                    Meter.Utility.WATER,
                    LocalDate.of(2027, 1, 1),
                    BigDecimal.ONE));
    var before = f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class);
    assertThatThrownBy(() ->
            withActor(
                f,
                () ->
                    f.handler.amendFuture(
                        f.actor,
                        UUID.randomUUID(),
                        first.tariffId(),
                        1,
                        UUID.randomUUID(),
                        false,
                        BigDecimal.TEN,
                        UUID.randomUUID(),
                        "Unretained proof")))
        .isInstanceOf(RuntimeException.class);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isEqualTo(before);
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_source_correction", Integer.class))
        .isZero();
    assertThat(f.rates.find(first.tariffId()).orElseThrow().revision()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  void unexpectedFutureRecordedResultProtectsTariffAndRollsBackTheRequest() throws Exception {
    var f = setup();
    var student = UUID.randomUUID();
    f.jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    f.jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic tariff','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    f.tx.executeWithoutResult(s -> {
      var result = UUID.randomUUID();
      var revision = UUID.randomUUID();
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          result,
          student,
          LocalDate.of(2027, 1, 1),
          revision);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}','{}',?,?)",
          revision,
          result,
          Timestamp.from(NOW),
          f.actor);
    });
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    assertThat(
            new TariffProtectedBasisRepositoryAdapter(named)
                .hasRecordedResultFrom(LocalDate.of(2027, 1, 1)))
        .isTrue();
    var assignmentRevision =
        new MeterAssignmentReadRepositoryAdapter(named)
            .find(f.assignment)
            .orElseThrow()
            .revision()
            .id()
            .toString();
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            withActor(
                f,
                () ->
                    f.handler.schedule(
                        f.actor,
                        UUID.randomUUID(),
                        f.assignment,
                        assignmentRevision,
                        Meter.Utility.WATER,
                        LocalDate.of(2027, 1, 1),
                        BigDecimal.ONE)));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_tariff", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void amendmentWaitsForSourceGuardAndRejectsMonthThatBecameEffectiveWhileWaiting()
      throws Exception {
    var f = setup();
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    var assignment =
        new MeterAssignmentReadRepositoryAdapter(named).find(f.assignment).orElseThrow();
    var scheduled =
        f.tx.execute(status ->
            f.handler.schedule(
                f.actor,
                UUID.randomUUID(),
                f.assignment,
                assignment.revision().id().toString(),
                Meter.Utility.WATER,
                LocalDate.of(2027, 1, 1),
                BigDecimal.TEN));
    var instant =
        new java.util.concurrent.atomic.AtomicReference<>(Instant.parse("2026-12-31T16:59:59Z"));
    Clock clock =
        new Clock() {
          public ZoneId getZone() {
            return VN;
          }

          public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant.get(), zone);
          }

          public Instant instant() {
            return instant.get();
          }
        };
    var commands =
        new ManageTariffHandler(
            f.tx.getTransactionManager(),
            clock,
            VN,
            new RequestWriteRepositoryAdapter(named, JsonMapper.builder().build()),
            new MeterAssignmentReadRepositoryAdapter(named),
            new MeterWriteRepositoryAdapter(named),
            f.rates,
            new TariffProtectedBasisRepositoryAdapter(named),
            new TariffWriteRepositoryAdapter(named),
            new SourceCorrectionWriteRepositoryAdapter(named),
            JsonMapper.builder().build(),
            entry -> {});
    var held = new java.util.concurrent.CountDownLatch(1);
    var release = new java.util.concurrent.CountDownLatch(1);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      try {
        var source =
            pool.submit(() ->
                f.tx.executeWithoutResult(status -> {
                  new MeterWriteRepositoryAdapter(named)
                      .lock(Set.of(assignment.revision().assignment().meterId()));
                  held.countDown();
                  try {
                    if (!release.await(15, java.util.concurrent.TimeUnit.SECONDS))
                      throw new IllegalStateException("release timeout");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }));
        assertThat(held.await(15, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
        var amendment =
            pool.submit(() ->
                f.tx.execute(status ->
                    commands.amendFuture(
                        f.actor,
                        UUID.randomUUID(),
                        scheduled.tariffId(),
                        1,
                        UUID.randomUUID(),
                        false,
                        BigDecimal.ONE,
                        f.correctionEvidence,
                        "Boundary amendment")));
        vn.edu.hust.dmhust.support.LockWaits.awaitWaiters(f.jdbc, 1);
        instant.set(Instant.parse("2026-12-31T17:00:01Z"));
        release.countDown();
        source.get(15, java.util.concurrent.TimeUnit.SECONDS);
        assertThatThrownBy(() -> amendment.get(15, java.util.concurrent.TimeUnit.SECONDS))
            .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThat(f.rates.find(scheduled.tariffId()).orElseThrow().revision()).isEqualTo(1);
        assertThat(
                f.jdbc.queryForObject(
                    "SELECT count(*) FROM finance_source_correction", Integer.class))
            .isZero();
        assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
            .isOne();
      } finally {
        release.countDown();
      }
    }
  }
}
