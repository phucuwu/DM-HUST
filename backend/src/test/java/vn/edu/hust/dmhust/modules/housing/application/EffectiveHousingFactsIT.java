package vn.edu.hust.dmhust.modules.housing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadMonthlyRentHandler;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.HousingFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.RentSegment;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/**
 * FC-6 on real PostgreSQL: Finance's {@link EffectiveHousingFactsPort}, as wired in the
 * application, answers from housing's existing {@code room_type_association} and {@code
 * room_type_rent_price} rows (F15-P00-02).
 */
class EffectiveHousingFactsIT extends HousingWebIT {

  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate OPENED = LocalDate.of(2026, 1, 1);
  private static final YearMonth NOV = YearMonth.of(2026, 11);
  private static final YearMonth DEC = YearMonth.of(2026, 12);
  private static final YearMonth JAN = YearMonth.of(2027, 1);

  @Autowired EffectiveHousingFactsPort facts;
  @Autowired PlatformTransactionManager transactions;

  private HousingFixtures.Type standard;
  private HousingFixtures.Type premium;
  private UUID building;

  @BeforeEach
  void types() {
    standard = fixtures.roomType(unique("Std"), 4, 1_000_000, "ACTIVE", OPENED);
    premium = fixtures.roomType(unique("Pre"), 2, 2_000_000, "ACTIVE", OPENED);
    building = fixtures.building(5);
  }

  private void rent(HousingFixtures.Type type, long amount, LocalDate from) {
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (?, ?, ?, ?, now())",
        UUID.randomUUID(),
        type.id(),
        amount,
        from);
  }

  private static Instant at(LocalDate day) {
    return day.atStartOfDay(VN).toInstant();
  }

  private static Instant at(YearMonth month) {
    return at(month.atDay(1));
  }

  private HousingFactsBatch read(Set<UUID> rooms, YearMonth month, Map<UUID, String> expected) {
    var readOnly = new TransactionTemplate(transactions);
    readOnly.setReadOnly(true);
    return readOnly.execute(s -> {
      var answer = facts.readFacts(rooms, at(month), at(month.plusMonths(1)), expected);
      // A pure read: no row lock of this transaction is left behind.
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM pg_locks WHERE pid=pg_backend_pid()"
                      + " AND locktype IN ('tuple','transactionid','advisory')",
                  Long.class))
          .isZero();
      return answer;
    });
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("BR-RT-04")
  @Tag("BR-RT-14")
  void aMidMonthRentChangeSplitsTheMonthAtVietnamMidnight() {
    UUID room = fixtures.room(building, "1", standard, OPENED);
    rent(standard, 1_200_000, LocalDate.of(2026, 12, 15));

    var december = read(Set.of(room), DEC, Map.of());

    assertThat(december.segments())
        .extracting(
            RentSegment::roomTypeId,
            RentSegment::from,
            RentSegment::toExclusive,
            s -> s.monthlyRentVnd())
        .containsExactly(
            tuple(
                standard.id(),
                Instant.parse("2026-11-30T17:00:00Z"),
                Instant.parse("2026-12-14T17:00:00Z"),
                BigInteger.valueOf(1_000_000)),
            tuple(
                standard.id(),
                Instant.parse("2026-12-14T17:00:00Z"),
                Instant.parse("2026-12-31T17:00:00Z"),
                BigInteger.valueOf(1_200_000)));
    Coverage coverage = december.coverage().get(room);
    assertThat(coverage.complete()).isTrue();
    assertThat(coverage.from()).isEqualTo(at(DEC));
    assertThat(coverage.toExclusive()).isEqualTo(at(JAN));
    String revision = december.revisions().get(room);
    assertThat(revision).startsWith("housing-v1:");
    assertThat(december.segments())
        .allSatisfy(s -> {
          assertThat(s.revision()).isEqualTo(revision);
          assertThat(s.sourceRef()).startsWith("room_type_association:");
        });
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-03")
  @Tag("BR-RT-15")
  void aRoomTypeChangeIsASegmentOfTheNewTypeAndRate() {
    UUID room = fixtures.room(building, "1", standard, OPENED);
    fixtures.association(room, premium, LocalDate.of(2027, 1, 10));

    var january = read(Set.of(room), JAN, Map.of());

    assertThat(january.segments())
        .extracting(RentSegment::roomTypeId, RentSegment::from, s -> s.monthlyRentVnd())
        .containsExactly(
            tuple(standard.id(), at(JAN), BigInteger.valueOf(1_000_000)),
            tuple(premium.id(), at(LocalDate.of(2027, 1, 10)), BigInteger.valueOf(2_000_000)));
    assertThat(january.segments().getLast().toExclusive()).isEqualTo(at(JAN.plusMonths(1)));
    assertThat(january.coverage().get(room).complete()).isTrue();
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-15")
  @Tag("BR-RT-16")
  void anOldRateAndItsRevisionSurviveALaterSchedule() {
    UUID room = fixtures.room(building, "1", standard, OPENED);
    var before = read(Set.of(room), NOV, Map.of());
    String decemberBefore = read(Set.of(room), DEC, Map.of()).revisions().get(room);

    rent(standard, 1_500_000, LocalDate.of(2026, 12, 1)); // later schedule, outside November

    var after = read(Set.of(room), NOV, Map.of(room, before.revisions().get(room)));
    assertThat(after.segments())
        .extracting(s -> s.monthlyRentVnd())
        .containsExactly(BigInteger.valueOf(1_000_000));
    assertThat(after.revisions()).isEqualTo(before.revisions());
    assertThat(after.coverage().get(room).complete()).isTrue();

    // Inside December the new row decides the rent, so December's revision moved.
    var december = read(Set.of(room), DEC, Map.of(room, decemberBefore));
    assertThat(december.segments())
        .extracting(s -> s.monthlyRentVnd())
        .containsExactly(BigInteger.valueOf(1_500_000));
    assertThat(december.coverage().get(room).complete()).isFalse();
    assertThat(december.coverage().get(room).reasons())
        .containsExactly(SourceProblem.REVISION_MISMATCH);
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("BR-RT-04")
  void completenessReportsMissingInconsistentAndRoomsCreatedMidMonth() {
    UUID unknown = UUID.randomUUID();
    UUID createdMidMonth = fixtures.room(building, "1", standard, LocalDate.of(2026, 12, 20));
    HousingFixtures.Type late =
        fixtures.roomType(unique("Late"), 2, 900_000, "ACTIVE", LocalDate.of(2026, 12, 10));
    UUID beforeRent = fixtures.room(building, "1", late, LocalDate.of(2026, 12, 1));

    var december = read(Set.of(unknown, createdMidMonth, beforeRent), DEC, Map.of());

    assertThat(december.coverage().get(unknown).reasons()).containsExactly(SourceProblem.MISSING);
    assertThat(december.revisions().get(unknown)).isNotBlank();
    // Before its creation the room did not exist: complete, starting on the 20th.
    assertThat(december.coverage().get(createdMidMonth).complete()).isTrue();
    assertThat(december.segments())
        .filteredOn(s -> s.roomId().equals(createdMidMonth))
        .extracting(RentSegment::from)
        .containsExactly(at(LocalDate.of(2026, 12, 20)));
    // A type without rent in force for part of an association is never filled in.
    assertThat(december.coverage().get(beforeRent).reasons())
        .containsExactly(SourceProblem.INCONSISTENT);
    assertThat(december.segments())
        .filteredOn(s -> s.roomId().equals(beforeRent))
        .extracting(RentSegment::from)
        .containsExactly(at(LocalDate.of(2026, 12, 10)));

    // An expected revision of a room that was not requested leaves no room complete.
    var stray = read(Set.of(createdMidMonth), DEC, Map.of(unknown, "housing-v1:x"));
    assertThat(stray.coverage().get(createdMidMonth).reasons()).contains(SourceProblem.MISSING);
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("BR-RT-04")
  @Tag("BR-RT-09")
  @Tag("BR-RT-14")
  void financesRentReaderPricesEachNightAtTheRateOfItsBilledPeriod() {
    UUID room = fixtures.room(building, "1", standard, OPENED);
    rent(standard, 1_240_000, LocalDate.of(2026, 12, 16));
    UUID student = UUID.randomUUID();
    // A residency double, keyed by student as ReadMonthlyRentHandler still requires (see FC-5).
    ResidencyFactsPort residency =
        (students, from, to, expected) ->
            new ResidencyFactsBatch(
                List.of(
                    new ResidencySegment(
                        student,
                        UUID.randomUUID(),
                        room,
                        from,
                        to,
                        "CheckedIn",
                        false,
                        from,
                        "1",
                        "synthetic")),
                Map.of(student, new Coverage(true, Set.of(), from, to)),
                Map.of(student, "1"));
    var reader = new ReadMonthlyRentHandler(residency, facts);

    var rent =
        new TransactionTemplate(transactions)
            .execute(s -> reader.read(student, DEC, Map.of(), Map.of()));

    // 15 nights at 1,000,000 and 16 nights at 1,240,000, each over December's 31 days.
    assertThat(rent.lines()).hasSize(2);
    // 483,870.97 + 640,000 = 1,123,870.97, half-up.
    assertThat(rent.total()).isEqualTo(BigInteger.valueOf(1_123_871));
  }
}
