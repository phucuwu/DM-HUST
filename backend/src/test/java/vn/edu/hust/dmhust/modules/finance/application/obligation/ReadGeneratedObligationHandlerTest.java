package vn.edu.hust.dmhust.modules.finance.application.obligation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationRow;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationSnapshot;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.HousingFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationChange;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationConflict;
import vn.edu.hust.dmhust.modules.finance.contract.RentSegment;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;

/** Residency attribution of NO_CHARGE results that name no room, with port doubles. */
class ReadGeneratedObligationHandlerTest {

  private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
  private static final Instant FROM = Instant.parse("2026-10-31T17:00:00Z");
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2027-01-15T00:00:00Z"), ZoneOffset.UTC);

  @BeforeEach
  void transaction() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
  }

  @AfterEach
  void noTransaction() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void moreThanAThousandResidencyRoomsAreReadInBatchesOfAThousand() {
    UUID type = UUID.randomUUID();
    var rows = new ArrayList<GeneratedObligationRow>();
    var roomOf = new HashMap<UUID, UUID>();
    for (int i = 0; i < 2_500; i++) {
      UUID student = UUID.randomUUID();
      roomOf.put(student, UUID.randomUUID());
      rows.add(
          new GeneratedObligationRow(
              "NO_CHARGE",
              null,
              UUID.randomUUID(),
              student,
              NOV,
              UUID.randomUUID(),
              null,
              null,
              GeneratedObligationRow.NO_ROOMS));
    }
    var residencyBatches = new ArrayList<Integer>();
    var housingBatches = new ArrayList<Integer>();
    ResidencyFactsPort residency =
        (students, from, to, expected) -> {
          residencyBatches.add(students.size());
          var facts = new ArrayList<ResidencySegment>();
          var coverage = new HashMap<UUID, Coverage>();
          var revisions = new HashMap<UUID, String>();
          for (UUID s : students) {
            UUID stay = UUID.randomUUID();
            facts.add(
                new ResidencySegment(
                    s, stay, roomOf.get(s), from, to, "CheckedIn", false, from, "1", "x"));
            coverage.put(s, new Coverage(true, Set.of(), from, to));
            revisions.put(stay, "1");
          }
          return new ResidencyFactsBatch(facts, coverage, revisions);
        };
    EffectiveHousingFactsPort housing =
        (rooms, from, to, expected) -> {
          if (rooms.size() > 1000) throw new IllegalArgumentException("Too many rooms");
          housingBatches.add(rooms.size());
          var segments = new ArrayList<RentSegment>();
          var coverage = new HashMap<UUID, Coverage>();
          var revisions = new HashMap<UUID, String>();
          for (UUID r : rooms) {
            segments.add(new RentSegment(r, type, from, to, BigInteger.ONE, from, "h", "x"));
            coverage.put(r, new Coverage(true, Set.of(), from, to));
            revisions.put(r, "h");
          }
          return new HousingFactsBatch(segments, coverage, revisions);
        };
    var handler =
        new ReadGeneratedObligationHandler(
            (r, t, s, f, to) -> new GeneratedObligationSnapshot(7, rows),
            residency,
            housing,
            CLOCK);

    var check =
        handler.checkChange(
            new ObligationChange(
                Set.of(), Set.of(type), Set.of(), FROM, Optional.empty(), "CAPACITY"));

    assertThat(residencyBatches).containsExactly(1000, 1000, 500);
    assertThat(housingBatches).containsExactly(1000, 1000, 500);
    assertThat(check.conflicts()).hasSize(2_500);
    Set<UUID> rooms = new HashSet<>();
    check.conflicts().forEach(c -> rooms.add(c.roomId().orElseThrow()));
    assertThat(rooms).isEqualTo(new HashSet<>(roomOf.values()));
    assertThat(check.conflicts())
        .extracting(ObligationConflict::roomTypeId)
        .containsOnly(Optional.of(type));
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void anUnreadableBasisIsNeverAttributedThroughResidency() {
    UUID student = UUID.randomUUID();
    var unreadable =
        new GeneratedObligationRow(
            "NO_CHARGE",
            null,
            UUID.randomUUID(),
            student,
            NOV,
            UUID.randomUUID(),
            null,
            null,
            GeneratedObligationRow.UNREADABLE);
    ResidencyFactsPort residency =
        (students, from, to, expected) -> {
          throw new AssertionError("An unreadable basis must not reach residency");
        };
    EffectiveHousingFactsPort housing =
        (rooms, from, to, expected) -> {
          throw new AssertionError("unused");
        };
    var handler =
        new ReadGeneratedObligationHandler(
            (r, t, s, f, to) -> new GeneratedObligationSnapshot(7, List.of(unreadable)),
            residency,
            housing,
            CLOCK);

    var check =
        handler.checkChange(
            new ObligationChange(
                Set.of(UUID.randomUUID()), Set.of(), Set.of(), FROM, Optional.empty(), "CAPACITY"));

    assertThat(check.allowed()).isFalse();
    assertThat(check.conflicts()).singleElement().satisfies(c -> assertThat(c.roomId()).isEmpty());
  }
}
