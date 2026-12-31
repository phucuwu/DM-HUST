package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadRoomUtilityHandler;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class RoomUtilitySourceRepositoryIT {
  private static final YearMonth MONTH = YearMonth.of(2024, 2);
  private static final Instant OPEN = Instant.parse("2024-01-31T17:00:00Z");
  private static final Instant CLOSE = Instant.parse("2024-02-29T17:00:00Z");
  private static final Instant NOW = CLOSE.plusSeconds(60);

  private record Fixture(
      JdbcTemplate jdbc,
      NamedParameterJdbcTemplate named,
      TransactionTemplate tx,
      UUID actor,
      UUID room,
      UUID meter,
      UUID assignment,
      UUID source,
      ReadRoomUtilityHandler handler) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var h = new HousingFixtures(jdbc);
    var type = h.roomType(1, LocalDate.of(2024, 1, 1));
    var room = h.room(h.building(1), "101", type, LocalDate.of(2024, 1, 1));
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    var source = UUID.randomUUID();
    tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(named)
          .store(
              FinanceEvidence.create(
                  source,
                  FinanceEvidence.Kind.READING_SOURCE,
                  "text/plain",
                  "Synthetic observed register values".getBytes(StandardCharsets.UTF_8),
                  actor,
                  OPEN.minusSeconds(10)));
      new MeterWriteRepositoryAdapter(named)
          .insert(
              Meter.create(
                  meter, Meter.Utility.WATER, "m3", meter.toString(), new BigDecimal("1000")));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              assignment,
              new MeterAssignmentPolicy.Assignment(
                  meter, room, Meter.Utility.WATER, OPEN.minusSeconds(1), null),
              source,
              actor,
              OPEN);
    });
    var handler =
        new ReadRoomUtilityHandler(
            Clock.fixed(NOW, ZoneOffset.UTC),
            new RoomUtilitySourceReadRepositoryAdapter(named, JsonMapper.builder().build()));
    return new Fixture(jdbc, named, tx, actor, room, meter, assignment, source, handler);
  }

  private void tariff(Fixture f, BigDecimal price, LocalDate month) {
    f.tx.executeWithoutResult(s ->
        new TariffWriteRepositoryAdapter(f.named)
            .insert(
                UUID.randomUUID(),
                new UtilityTariff.Rate(f.assignment, Meter.Utility.WATER, month, price, 1, false),
                f.actor,
                OPEN));
  }

  private void readings(Fixture f, String open, String close, UUID closingEvidence) {
    f.tx.executeWithoutResult(s ->
        new ReadingWriteRepositoryAdapter(f.named)
            .insertAll(
                List.of(
                    new AcceptedReading(
                        new MeterReadingPolicy.Reading(f.meter, OPEN, new BigDecimal(open), "m3"),
                        f.source,
                        f.actor,
                        NOW),
                    new AcceptedReading(
                        new MeterReadingPolicy.Reading(f.meter, CLOSE, new BigDecimal(close), "m3"),
                        closingEvidence,
                        f.actor,
                        NOW))));
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-005-02")
  void persistedSourcesPriceLeapMonthAndRetainExactRevisionBasis() throws Exception {
    var f = fixture();
    tariff(f, new BigDecimal("1000"), MONTH.minusMonths(1).atDay(1));
    tariff(f, new BigDecimal("2500.25"), MONTH.atDay(1));
    tariff(f, new BigDecimal("9999"), MONTH.plusMonths(1).atDay(1));
    readings(f, "100", "110", f.source);
    var result = f.handler.read(f.room, Meter.Utility.WATER, MONTH);
    assertThat(result.charge().chargeVnd()).isEqualTo(BigInteger.valueOf(25003));
    assertThat(result.charge().segments())
        .singleElement()
        .satisfies(segment -> {
          assertThat(segment.quantity()).isEqualByComparingTo("10");
          assertThat(segment.from()).isEqualTo(OPEN);
          assertThat(segment.to()).isEqualTo(CLOSE);
          assertThat(segment.observations()).hasSize(2);
        });
    assertThat(result.basis().tariffRevisions()).containsOnlyKeys(f.assignment);
    assertThat(result.basis().segments().getFirst().assignmentRevision()).isNotNull();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.handler.read(UUID.randomUUID(), Meter.Utility.WATER, MONTH));
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-005-02")
  void missingReadingsOrTariffOrUnfinishedMonthNeverBecomeZero() throws Exception {
    var f = fixture();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.handler.read(f.room, Meter.Utility.WATER, MONTH));
    readings(f, "100", "110", f.source);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.handler.read(f.room, Meter.Utility.WATER, MONTH));
    tariff(f, BigDecimal.TEN, MONTH.atDay(1));
    var beforeEnd =
        new ReadRoomUtilityHandler(
            Clock.fixed(CLOSE.minusSeconds(1), ZoneOffset.UTC),
            new RoomUtilitySourceReadRepositoryAdapter(f.named, JsonMapper.builder().build()));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> beforeEnd.read(f.room, Meter.Utility.WATER, MONTH));
  }

  private UUID rollover(Fixture f, UUID meter, String opening, String closing) {
    var id = UUID.randomUUID();
    var bytes =
        JsonMapper.builder()
            .build()
            .writeValueAsBytes(
                Map.of(
                    "version",
                    "v1",
                    "meterId",
                    meter.toString(),
                    "registerLimit",
                    "1000",
                    "cycleCount",
                    1,
                    "observations",
                    List.of(
                        Map.of("observedAt", OPEN.toString(), "registerValue", opening),
                        Map.of("observedAt", CLOSE.toString(), "registerValue", closing)),
                    "reason",
                    "Synthetic documented cycle"));
    f.tx.executeWithoutResult(s ->
        new EvidenceWriteRepositoryAdapter(f.named)
            .store(
                FinanceEvidence.create(
                    id,
                    FinanceEvidence.Kind.ROLLOVER,
                    "application/json",
                    bytes,
                    f.actor,
                    NOW.minusSeconds(1))));
    return id;
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-005-02")
  void retainedRolloverMustMatchTheActualMeterAndBothObservedEndpoints() throws Exception {
    var f = fixture();
    tariff(f, BigDecimal.TEN, MONTH.atDay(1));
    var proof = rollover(f, f.meter, "990", "10");
    readings(f, "990", "10", proof);
    var result = f.handler.read(f.room, Meter.Utility.WATER, MONTH);
    assertThat(result.charge().chargeVnd()).isEqualTo(BigInteger.valueOf(200));
    assertThat(result.charge().segments().getFirst().observations().getLast().rolloverEvidence())
        .isEqualTo(proof);
    var wrong = fixture();
    tariff(wrong, BigDecimal.TEN, MONTH.atDay(1));
    var foreignProof = rollover(wrong, UUID.randomUUID(), "990", "10");
    readings(wrong, "990", "10", foreignProof);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> wrong.handler.read(wrong.room, Meter.Utility.WATER, MONTH));
    var undocumented = fixture();
    tariff(undocumented, BigDecimal.TEN, MONTH.atDay(1));
    readings(undocumented, "990", "10", undocumented.source);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> undocumented.handler.read(undocumented.room, Meter.Utility.WATER, MONTH));
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-005-02")
  void inconsistentCurrentProjectionsCannotBecomeAChargeBasis() throws Exception {
    var f = fixture();
    tariff(f, BigDecimal.TEN, MONTH.atDay(1));
    readings(f, "100", "110", f.source);
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_reading SET register_value=register_value+1 WHERE meter_id=?", f.meter);
      assertThatIllegalStateException()
          .isThrownBy(() -> f.handler.read(f.room, Meter.Utility.WATER, MONTH));
      s.setRollbackOnly();
    });
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_reading SET observed_at=? WHERE meter_id=? AND observed_at=?",
          java.sql.Timestamp.from(CLOSE.plusSeconds(1)),
          f.meter,
          java.sql.Timestamp.from(CLOSE));
      assertThatIllegalStateException()
          .isThrownBy(() -> f.handler.read(f.room, Meter.Utility.WATER, MONTH));
      s.setRollbackOnly();
    });
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_tariff SET unit_price=unit_price+1 WHERE assignment_scope=?",
          f.assignment);
      assertThatIllegalStateException()
          .isThrownBy(() -> f.handler.read(f.room, Meter.Utility.WATER, MONTH));
      s.setRollbackOnly();
    });
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_meter_assignment SET effective_to=? WHERE id=?",
          java.sql.Timestamp.from(CLOSE.minusSeconds(1)),
          f.assignment);
      assertThatIllegalStateException()
          .isThrownBy(() -> f.handler.read(f.room, Meter.Utility.WATER, MONTH));
      s.setRollbackOnly();
    });
    // The current revision names another room than the row: neither room may leave it out.
    var h = new HousingFixtures(f.jdbc);
    var other =
        h.room(
            h.building(1),
            "102",
            h.roomType(1, LocalDate.of(2024, 1, 1)),
            LocalDate.of(2024, 1, 1));
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_meter_assignment SET room_id=? WHERE id=?", other, f.assignment);
      for (var asked : List.of(f.room, other)) {
        assertThatIllegalStateException()
            .isThrownBy(() -> f.handler.read(asked, Meter.Utility.WATER, MONTH));
        assertThatIllegalStateException()
            .isThrownBy(
                () -> f.handler.readRooms(Set.of(asked), MONTH).read(asked, Meter.Utility.WATER));
      }
      s.setRollbackOnly();
    });
    assertThat(f.handler.read(f.room, Meter.Utility.WATER, MONTH).charge().chargeVnd())
        .isEqualTo(BigInteger.valueOf(100));
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-005-02")
  void severalRoomsReadInOneStatementMatchEachRoomReadAlone() throws Exception {
    var f = fixture();
    tariff(f, new BigDecimal("2500.25"), MONTH.atDay(1));
    readings(f, "100", "110", f.source);
    var h = new HousingFixtures(f.jdbc);
    var type = h.roomType(1, LocalDate.of(2024, 1, 1));
    var building = h.building(1);
    var empty = h.room(building, "201", type, LocalDate.of(2024, 1, 1));
    var unproven = h.room(building, "202", type, LocalDate.of(2024, 1, 1));
    // The same meter readings elsewhere, closing on a rollover proof of another meter.
    var second =
        new Fixture(
            f.jdbc,
            f.named,
            f.tx,
            f.actor,
            unproven,
            UUID.randomUUID(),
            UUID.randomUUID(),
            f.source,
            f.handler);
    f.tx.executeWithoutResult(s -> {
      new MeterWriteRepositoryAdapter(f.named)
          .insert(
              Meter.create(
                  second.meter,
                  Meter.Utility.WATER,
                  "m3",
                  second.meter.toString(),
                  new BigDecimal("1000")));
      new MeterAssignmentWriteRepositoryAdapter(f.named)
          .insert(
              second.assignment,
              new MeterAssignmentPolicy.Assignment(
                  second.meter, unproven, Meter.Utility.WATER, OPEN.minusSeconds(1), null),
              f.source,
              f.actor,
              OPEN);
    });
    tariff(second, BigDecimal.TEN, MONTH.atDay(1));
    readings(second, "990", "10", rollover(second, UUID.randomUUID(), "990", "10"));

    var counted = org.mockito.Mockito.spy(f.named);
    var rooms = Set.of(f.room, empty);
    var together =
        new RoomUtilitySourceReadRepositoryAdapter(counted, JsonMapper.builder().build())
            .readRooms(rooms, MONTH, NOW);
    var alone = new RoomUtilitySourceReadRepositoryAdapter(f.named, JsonMapper.builder().build());
    for (var utility : Meter.Utility.values())
      for (var room : List.of(f.room, empty))
        assertThat(together.read(room, utility)).isEqualTo(alone.read(room, utility, MONTH, NOW));
    assertThat(together.read(f.room, Meter.Utility.WATER).segments()).hasSize(1);
    assertThat(together.read(empty, Meter.Utility.WATER).segments()).isEmpty();
    // A proof that does not match its readings fails the read, alone or with other rooms.
    assertThatIllegalArgumentException()
        .isThrownBy(() -> alone.read(unproven, Meter.Utility.WATER, MONTH, NOW));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> alone.readRooms(Set.of(f.room, unproven), MONTH, NOW));
    org.mockito.Mockito.verify(counted, org.mockito.Mockito.times(1))
        .query(
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.any(
                org.springframework.jdbc.core.namedparam.SqlParameterSource.class),
            org.mockito.ArgumentMatchers.any(
                org.springframework.jdbc.core.RowCallbackHandler.class));
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-005-02")
  void replacementPricesBothMeterSegmentsAndRoundsOnlyTheRoomTotal() throws Exception {
    var f = fixture();
    var boundary = Instant.parse("2024-02-14T17:00:00Z");
    tariff(f, new BigDecimal("0.05"), MONTH.atDay(1));
    var nextMeter = UUID.randomUUID();
    var nextAssignment = UUID.randomUUID();
    var evidence = UUID.randomUUID();
    f.tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(f.named)
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.REPLACEMENT,
                  "text/plain",
                  "Synthetic meter replacement evidence".getBytes(StandardCharsets.UTF_8),
                  f.actor,
                  NOW));
      new MeterWriteRepositoryAdapter(f.named)
          .insert(Meter.create(nextMeter, Meter.Utility.WATER, "m3", nextMeter.toString(), null));
      var writes = new MeterAssignmentWriteRepositoryAdapter(f.named);
      writes.close(
          f.assignment,
          1,
          new MeterAssignmentPolicy.Assignment(
              f.meter, f.room, Meter.Utility.WATER, OPEN.minusSeconds(1), null),
          boundary,
          evidence,
          "Synthetic replacement",
          f.actor,
          NOW);
      writes.insert(
          nextAssignment,
          new MeterAssignmentPolicy.Assignment(
              nextMeter, f.room, Meter.Utility.WATER, boundary, null),
          evidence,
          f.actor,
          NOW);
      new TariffWriteRepositoryAdapter(f.named)
          .insert(
              UUID.randomUUID(),
              new UtilityTariff.Rate(
                  nextAssignment,
                  Meter.Utility.WATER,
                  MONTH.atDay(1),
                  new BigDecimal("0.05"),
                  1,
                  false),
              f.actor,
              NOW);
      new ReadingWriteRepositoryAdapter(f.named)
          .insertAll(
              List.of(
                  new AcceptedReading(
                      new MeterReadingPolicy.Reading(f.meter, OPEN, BigDecimal.ZERO, "m3"),
                      f.source,
                      f.actor,
                      NOW),
                  new AcceptedReading(
                      new MeterReadingPolicy.Reading(f.meter, boundary, BigDecimal.TEN, "m3"),
                      evidence,
                      f.actor,
                      NOW),
                  new AcceptedReading(
                      new MeterReadingPolicy.Reading(nextMeter, boundary, BigDecimal.ZERO, "m3"),
                      evidence,
                      f.actor,
                      NOW),
                  new AcceptedReading(
                      new MeterReadingPolicy.Reading(nextMeter, CLOSE, BigDecimal.TEN, "m3"),
                      f.source,
                      f.actor,
                      NOW)));
    });
    var result = f.handler.read(f.room, Meter.Utility.WATER, MONTH);
    assertThat(result.charge().chargeVnd()).isEqualTo(BigInteger.ONE);
    assertThat(result.charge().segments()).hasSize(2);
    assertThat(result.basis().tariffRevisions()).containsOnlyKeys(f.assignment, nextAssignment);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-005-02")
  void concurrentCorrectionIsInvisibleUntilCommitAndChangesTheRetainedBasisAfterCommit()
      throws Exception {
    var f = fixture();
    tariff(f, BigDecimal.TEN, MONTH.atDay(1));
    readings(f, "100", "110", f.source);
    var closingId =
        f.jdbc.queryForObject(
            "SELECT id FROM finance_reading WHERE meter_id=? AND observed_at=?",
            UUID.class,
            f.meter,
            java.sql.Timestamp.from(CLOSE));
    var evidence = UUID.randomUUID();
    var origin =
        new SourceCorrection(
            UUID.randomUUID(),
            "READING",
            closingId,
            "1",
            "2",
            evidence,
            "Synthetic source correction",
            f.actor,
            NOW);
    f.tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(f.named)
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic actual observation correction".getBytes(StandardCharsets.UTF_8),
                  f.actor,
                  NOW));
      new SourceCorrectionWriteRepositoryAdapter(f.named).insert(origin);
    });
    var written = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var executor = Executors.newSingleThreadExecutor()) {
      var writer =
          executor.submit(() ->
              f.tx.executeWithoutResult(s -> {
                new ReadingWriteRepositoryAdapter(f.named)
                    .correct(
                        closingId,
                        1,
                        new MeterReadingPolicy.Reading(f.meter, CLOSE, new BigDecimal("111"), "m3"),
                        origin);
                written.countDown();
                try {
                  if (!release.await(10, TimeUnit.SECONDS))
                    throw new IllegalStateException("Release timed out");
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(e);
                }
              }));
      ReadRoomUtilityHandler.Result before;
      try {
        assertThat(written.await(10, TimeUnit.SECONDS)).isTrue();
        before = f.handler.read(f.room, Meter.Utility.WATER, MONTH);
        assertThat(before.charge().chargeVnd()).isEqualTo(BigInteger.valueOf(100));
      } finally {
        release.countDown();
      }
      writer.get(10, TimeUnit.SECONDS);
      var after = f.handler.read(f.room, Meter.Utility.WATER, MONTH);
      assertThat(after.charge().chargeVnd()).isEqualTo(BigInteger.valueOf(110));
      assertThat(after.basis().segments().getFirst().observations().getLast().readingRevision())
          .isNotEqualTo(
              before.basis().segments().getFirst().observations().getLast().readingRevision());
      assertThat(before.charge().chargeVnd()).isEqualTo(BigInteger.valueOf(100));
    }
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-005-02")
  void observedZeroConsumptionIsDistinctFromAMissingExactMonthBoundary() throws Exception {
    var zero = fixture();
    tariff(zero, BigDecimal.TEN, MONTH.atDay(1));
    readings(zero, "100", "100", zero.source);
    assertThat(zero.handler.read(zero.room, Meter.Utility.WATER, MONTH).charge().chargeVnd())
        .isZero();
    var incomplete = fixture();
    tariff(incomplete, BigDecimal.TEN, MONTH.atDay(1));
    incomplete.tx.executeWithoutResult(s ->
        new ReadingWriteRepositoryAdapter(incomplete.named)
            .insertAll(
                List.of(
                    new AcceptedReading(
                        new MeterReadingPolicy.Reading(
                            incomplete.meter, OPEN, BigDecimal.ZERO, "m3"),
                        incomplete.source,
                        incomplete.actor,
                        NOW),
                    new AcceptedReading(
                        new MeterReadingPolicy.Reading(
                            incomplete.meter, CLOSE.minusSeconds(60), BigDecimal.TEN, "m3"),
                        incomplete.source,
                        incomplete.actor,
                        NOW))));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> incomplete.handler.read(incomplete.room, Meter.Utility.WATER, MONTH));
  }
}
