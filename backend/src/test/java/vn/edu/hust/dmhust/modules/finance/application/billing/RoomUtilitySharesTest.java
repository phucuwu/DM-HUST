package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthlyChargeAdmissionHandler.Share;
import vn.edu.hust.dmhust.modules.finance.application.port.read.RoomUtilitySourceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRoster;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRosterPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.RoomUtilityCharge;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;

/** Pure behaviour over stand-in roster and meter snapshots; the PostgreSQL proof is the IT. */
class RoomUtilitySharesTest {
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final YearMonth MONTH = YearMonth.of(2027, 3);
  private static final Instant FROM = MONTH.atDay(1).atStartOfDay(VN).toInstant();
  private static final Instant END = MONTH.plusMonths(1).atDay(1).atStartOfDay(VN).toInstant();
  private static final Instant AT = END.plusSeconds(3600);
  private static final Instant MAR_11 = MONTH.atDay(11).atStartOfDay(VN).toInstant();

  private final UUID room = UUID.randomUUID();
  private final UUID type = UUID.randomUUID();
  private final UUID a = new UUID(0, 1);
  private final UUID b = new UUID(0, 2);
  private final UUID c = new UUID(0, 3);
  private final List<ResidencySegment> segments = new ArrayList<>();
  private final AtomicReference<Coverage> coverage =
      new AtomicReference<>(new Coverage(true, Set.of(), FROM, END));
  private final AtomicReference<String> revision = new AtomicReference<>("room-roster-v1:a");
  private final AtomicInteger rosterReads = new AtomicInteger();
  private final Map<Meter.Utility, List<RoomUtilityCharge.Segment>> meters = new HashMap<>();
  private final Map<UUID, UUID> tariffs = new HashMap<>();

  private final ResidencyRosterPort rosters =
      (rooms, from, to) -> {
        rosterReads.incrementAndGet();
        return new ResidencyRoster(
            segments, Map.of(room, coverage.get()), Map.of(room, revision.get()));
      };

  private final RoomUtilitySourceReadRepository sources =
      (roomId, utility, month, at) ->
          new RoomUtilitySourceReadRepository.Snapshot(
              roomId, utility, month, at, meters.getOrDefault(utility, List.of()), tariffs);

  private final RoomUtilityShares shares =
      new RoomUtilityShares(
          new ReadRoomUtilityHandler(Clock.fixed(AT, ZoneOffset.UTC), sources),
          rosters,
          JsonMapper.builder().build());

  private void lived(UUID student, Instant from, String status, boolean held) {
    segments.add(
        new ResidencySegment(
            student,
            UUID.randomUUID(),
            room,
            from,
            END,
            status,
            held,
            from,
            "3",
            "ROOM_ASSIGNMENT:" + UUID.randomUUID()));
  }

  /**
   * One assignment of the whole month at {@code price}, {@code from} to {@code to} on its meter.
   */
  private void meter(
      Meter.Utility utility, Instant start, Instant stop, String used, String price) {
    var assignment = UUID.randomUUID();
    var unit = utility == Meter.Utility.ELECTRICITY ? "kWh" : "m3";
    var meter = Meter.create(UUID.randomUUID(), utility, unit, "M-" + assignment, null);
    var rates =
        price == null
            ? List.<UtilityTariff.Rate>of()
            : List.of(
                new UtilityTariff.Rate(
                    assignment, utility, MONTH.atDay(1), new BigDecimal(price), 1, false));
    meters
        .computeIfAbsent(utility, u -> new ArrayList<>())
        .add(
            new RoomUtilityCharge.Segment(
                assignment,
                room,
                meter,
                start,
                stop.equals(END) ? null : stop,
                UUID.randomUUID(),
                List.of(
                    new RoomUtilityCharge.Observation(
                        start, BigDecimal.ZERO, UUID.randomUUID(), null),
                    new RoomUtilityCharge.Observation(
                        stop, new BigDecimal(used), UUID.randomUUID(), null)),
                rates));
    tariffs.put(assignment, UUID.randomUUID());
  }

  private Share share(UUID student, int nights) {
    return shares.share(student, MONTH, room, type, nights, Meter.Utility.ELECTRICITY, AT);
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-02")
  void theDenominatorIsEveryCheckedInNightAndAHeldPlaceAddsNothing() {
    lived(a, FROM, "CheckedIn", false);
    lived(b, FROM, "Allocated", true);
    lived(c, MAR_11, "CheckedIn", false);
    meter(Meter.Utility.ELECTRICITY, FROM, END, "100", "3000");

    var forA = share(a, 31);
    var forC = share(c, 21);
    assertThat(forA.problems()).isEmpty();
    assertThat(forA.rosterRevision()).isEqualTo("room-roster-v1:a");
    assertThat(forA.lines().getFirst().roundedAmount()).isEqualTo(BigInteger.valueOf(178_846));
    assertThat(forC.lines().getFirst().roundedAmount()).isEqualTo(BigInteger.valueOf(121_154));
    assertThat(forA.lines().getFirst().assignmentRevision()).isEqualTo("room-roster-v1:a");
    assertThat(share(b, 0).gap())
        .as("a held place has no night, so it has no share")
        .isEqualTo(RoomUtilityShares.ROSTER_GAP);
    assertThat(share(a, 30).problems())
        .as("the roster and the rent disagree on the student's nights")
        .containsExactly(SourceProblem.INCONSISTENT);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void anIncompleteRosterOrAnUnknownStatusIsAGapNeverAShare() {
    lived(a, FROM, "CheckedIn", false);
    meter(Meter.Utility.ELECTRICITY, FROM, END, "100", "3000");
    coverage.set(new Coverage(false, Set.of(SourceProblem.UNAVAILABLE), FROM, END));
    var unavailable = share(a, 31);
    assertThat(unavailable.gap()).isEqualTo(RoomUtilityShares.ROSTER_GAP);
    assertThat(unavailable.problems()).containsExactly(SourceProblem.UNAVAILABLE);
    assertThat(unavailable.rosterRevision()).isNull();

    coverage.set(new Coverage(true, Set.of(), FROM, MAR_11));
    assertThat(share(a, 31).problems()).containsExactly(SourceProblem.MISSING);

    coverage.set(new Coverage(true, Set.of(), FROM, END));
    lived(b, FROM, "CheckedOut", false);
    assertThat(share(a, 31).problems()).containsExactly(SourceProblem.INCONSISTENT);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void aMissingTariffOrReadingIsMissingAndSeveralUnitRatesAreNotStated() {
    lived(a, FROM, "CheckedIn", false);
    meter(Meter.Utility.ELECTRICITY, FROM, END, "100", null);
    var noTariff = share(a, 31);
    assertThat(noTariff.gap()).isEqualTo(RoomUtilityShares.SOURCE_GAP);
    assertThat(noTariff.problems()).containsExactly(SourceProblem.MISSING);
    assertThat(noTariff.lines()).isEmpty();

    meters.clear();
    meter(Meter.Utility.ELECTRICITY, FROM, MAR_11, "40", "3000");
    meter(Meter.Utility.ELECTRICITY, MAR_11, END, "60", "3500");
    assertThat(share(a, 31).gap()).isEqualTo(RoomUtilityShares.TARIFF_GAP);

    meters.clear();
    meter(Meter.Utility.ELECTRICITY, FROM, MAR_11, "40", "3000");
    meter(Meter.Utility.ELECTRICITY, MAR_11, END, "60", "3000");
    var replaced = share(a, 31);
    assertThat(replaced.problems()).isEmpty();
    assertThat(replaced.lines().getFirst().quantity()).isEqualByComparingTo("100");
    assertThat(replaced.lines().getFirst().roundedAmount()).isEqualTo(BigInteger.valueOf(300_000));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void oneAdmissionReadsEachRoomOnceAndTheRecheckRefusesAMovedRoster() {
    lived(a, FROM, "CheckedIn", false);
    lived(c, FROM, "CheckedIn", false);
    meter(Meter.Utility.ELECTRICITY, FROM, END, "100", "3000");
    meter(Meter.Utility.WATER, FROM, END, "10", "10000");
    var view = shares.scoped(MONTH, Set.of(room));
    for (var student : List.of(a, c))
      for (var utility : Meter.Utility.values())
        assertThat(view.share(student, MONTH, room, type, 31, utility, AT).problems()).isEmpty();
    assertThat(rosterReads).hasValue(1);

    shares.recheck(MONTH, Map.of(room, "room-roster-v1:a"));
    revision.set("room-roster-v1:b");
    assertThatThrownBy(() -> view.recheck(MONTH, Map.of(room, "room-roster-v1:a")))
        .isInstanceOfSatisfying(
            MonthlyChargeAdmission.SourceChanged.class,
            e ->
                assertThat(e.source())
                    .isEqualTo(MonthlyChargeAdmission.SourceChanged.Source.RESIDENCY_ROSTER));
    revision.set("room-roster-v1:a");
    coverage.set(new Coverage(false, Set.of(SourceProblem.UNAVAILABLE), FROM, END));
    assertThatThrownBy(() -> shares.recheck(MONTH, Map.of(room, "room-roster-v1:a")))
        .isInstanceOf(MonthlyChargeAdmission.SourceChanged.class);
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-03")
  void severalRoomsAreReadTogetherAndOneRoomsGapStaysItsOwn() {
    var other = UUID.randomUUID();
    lived(a, FROM, "CheckedIn", false);
    var elsewhere =
        new ResidencySegment(
            b, UUID.randomUUID(), other, FROM, END, "CheckedIn", false, FROM, "3", "x:1");
    meter(Meter.Utility.ELECTRICITY, FROM, END, "100", "3000");
    var asked = new ArrayList<Set<UUID>>();
    var together =
        new RoomUtilityShares(
            new ReadRoomUtilityHandler(
                Clock.fixed(AT, ZoneOffset.UTC),
                (roomId, utility, month, at) ->
                    new RoomUtilitySourceReadRepository.Snapshot(
                        roomId,
                        utility,
                        month,
                        at,
                        roomId.equals(room) ? meters.getOrDefault(utility, List.of()) : List.of(),
                        tariffs)),
            (rooms, from, to) -> {
              asked.add(rooms);
              return new ResidencyRoster(
                  List.of(segments.getFirst(), elsewhere),
                  Map.of(room, coverage.get(), other, coverage.get()),
                  Map.of(room, "room-roster-v1:a", other, "room-roster-v1:other"));
            },
            JsonMapper.builder().build());

    var view = together.scoped(MONTH, Set.of(room, other));
    var mine = view.share(a, MONTH, room, type, 31, Meter.Utility.ELECTRICITY, AT);
    var theirs = view.share(b, MONTH, other, type, 31, Meter.Utility.ELECTRICITY, AT);

    assertThat(asked).containsExactly(Set.of(room, other));
    assertThat(mine.problems()).isEmpty();
    assertThat(mine.rosterRevision()).isEqualTo("room-roster-v1:a");
    assertThat(mine.lines().getFirst().roundedAmount())
        .as("the other room's resident adds no night to this one")
        .isEqualTo(BigInteger.valueOf(300_000));
    assertThat(theirs.gap()).isEqualTo(RoomUtilityShares.SOURCE_GAP);
    assertThat(theirs.rosterRevision()).isEqualTo("room-roster-v1:other");
    assertThatThrownBy(
            () -> view.share(c, MONTH, UUID.randomUUID(), type, 31, Meter.Utility.ELECTRICITY, AT))
        .isInstanceOf(IllegalStateException.class);
  }
}
