package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;
import vn.edu.hust.dmhust.modules.finance.domain.BillableNightPolicy;

/** Contract C-09 on a real PostgreSQL, with 2.06's own night policy as the reader. */
class ResidencyFactsIT extends ResidencyIT {

  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);

  @Autowired private ResidencyFactsPort facts;

  @Test
  @Tag("AC-S2-F14-001-11")
  @Tag("BR-RM-40")
  void anOverstayIsBilledUntilTheRecordedCheckout() {
    UUID id = resident(room);
    LocalDate aug1 = LocalDate.of(2027, 8, 1);
    clock.set(hanoi(aug1, 9));

    ResidencyFactsBatch july = read(id, JUL_1, aug1, Map.of());

    assertThat(july.facts())
        .singleElement()
        .satisfies(s -> {
          assertThat(s.status()).isEqualTo("CheckedIn");
          assertThat(s.heldPlace()).isFalse();
          assertThat(s.from()).isEqualTo(hanoi(JUL_1, 0));
          assertThat(s.toExclusive()).isEqualTo(hanoi(aug1, 0));
        });
    assertThat(coverage(july, id).complete()).isTrue();
    assertThat(nights(july, YearMonth.of(2027, 7))).hasSize(31);

    checkOut(id, hanoi(LocalDate.of(2027, 7, 11), 9));
    assertThat(nights(read(id, JUL_1, aug1, Map.of()), YearMonth.of(2027, 7))).hasSize(10);
  }

  @Test
  void theHeldBedIsSentButNeverBilled() {
    UUID id = resident(room);
    clock.set(hanoi(MAR_1, 9));

    ResidencyFactsBatch february = read(id, FEB_1, MAR_1, Map.of());

    assertThat(february.facts())
        .extracting(
            ResidencySegment::status,
            ResidencySegment::heldPlace,
            ResidencySegment::from,
            ResidencySegment::toExclusive)
        .containsExactly(
            tuple("Allocated", true, hanoi(FEB_1, 0), ARRIVAL),
            tuple("CheckedIn", false, ARRIVAL, hanoi(MAR_1, 0)));
    assertThat(february.facts())
        .allSatisfy(s -> {
          assertThat(s.stayId()).isEqualTo(stayOf(id));
          assertThat(s.roomId()).isEqualTo(room);
          assertThat(s.recordedAt()).isEqualTo(ARRIVAL);
          assertThat(s.revision()).isEqualTo(revision(id));
          assertThat(s.sourceRef()).isEqualTo("ROOM_ASSIGNMENT:" + id);
        });
    assertThat(nights(february, YearMonth.of(2027, 2))).hasSize(28);
  }

  @Test
  void aMoveAtMidnightChangesTheRoomFromTheNextNight() {
    UUID source = resident(room);
    UUID target = room(1);
    LocalDate mar11 = LocalDate.of(2027, 3, 11);
    clock.set(hanoi(mar11, 9));
    transfer(source, target, hanoi(mar11, 0));
    clock.set(hanoi(APR_1, 9));

    ResidencyFactsBatch march = read(source, MAR_1, APR_1, Map.of());

    List<BillableNightPolicy.Night> nights = nights(march, YearMonth.of(2027, 3));
    assertThat(nights).hasSize(31);
    assertThat(nights.stream().filter(n -> n.roomId().equals(room))).hasSize(10);
    assertThat(nights.stream().filter(n -> n.roomId().equals(target))).hasSize(21);
    assertThat(march.revisions()).as("one stay").containsOnlyKeys(stayOf(source));
  }

  @Test
  void aLateCorrectionChangesTheFactsAndFailsTheOldRevision() {
    UUID id = resident(room);
    clock.set(hanoi(APR_1, 9));
    checkOut(id, hanoi(LocalDate.of(2027, 3, 21), 9));
    Map<UUID, String> billed = Map.of(stayOf(id), revision(id));
    ResidencyFactsBatch before = read(id, MAR_1, APR_1, billed);
    assertThat(coverage(before, id).complete()).isTrue();
    assertThat(nights(before, YearMonth.of(2027, 3))).hasSize(20);

    clock.set(hanoi(APR_1, 10));
    correct(event(id, "CHECKED_OUT"), hanoi(LocalDate.of(2027, 3, 11), 9));

    ResidencyFactsBatch after = read(id, MAR_1, APR_1, billed);
    assertThat(coverage(after, id).reasons()).containsExactly(SourceProblem.REVISION_MISMATCH);
    assertThat(after.revisions()).containsEntry(stayOf(id), revision(id)).isNotEqualTo(billed);
    assertThat(nights(after, YearMonth.of(2027, 3))).hasSize(10);
    assertThat(after.facts())
        .allSatisfy(s -> assertThat(s.recordedAt()).isEqualTo(hanoi(APR_1, 10)));
    assertThat(coverage(read(id, MAR_1, APR_1, after.revisions()), id).complete()).isTrue();
  }

  @Test
  void aReversedMoveOrArrivalLeavesNoSegment() {
    UUID mover = resident(room);
    UUID student = studentOf(mover);
    UUID stay = stayOf(mover);
    clock.set(hanoi(MAR_1, 9));
    UUID created = transfer(mover, room(1), hanoi(MAR_1, 9)).created().assignment().id();
    reverse(event(created, "TRANSFERRED_IN"));
    clock.set(hanoi(APR_1, 9));

    assertThat(read(mover, MAR_1, APR_1, Map.of()).facts())
        .singleElement()
        .satisfies(s -> assertThat(s.roomId()).isEqualTo(room));

    String billed = revision(mover);
    reverse(event(mover, "CHECKED_IN"));
    ResidencyFactsBatch none =
        facts.readFacts(Set.of(student), hanoi(MAR_1, 0), hanoi(APR_1, 0), Map.of(stay, billed));
    assertThat(none.facts()).isEmpty();
    assertThat(none.revisions()).as("the stay is still known").containsOnlyKeys(stay);
    assertThat(none.coverage().get(student).reasons())
        .containsExactly(SourceProblem.REVISION_MISMATCH);
  }

  @Test
  void theFutureIsNeverCovered() {
    UUID id = resident(room);
    clock.set(hanoi(MAR_1, 9));

    ResidencyFactsBatch running = read(id, MAR_1, APR_1, Map.of());
    assertThat(coverage(running, id).toExclusive()).isEqualTo(hanoi(MAR_1, 9));
    assertThat(running.facts())
        .singleElement()
        .satisfies(s -> assertThat(s.toExclusive()).isEqualTo(hanoi(MAR_1, 9)));

    ResidencyFactsBatch next = read(id, APR_1, LocalDate.of(2027, 5, 1), Map.of());
    assertThat(next.facts()).isEmpty();
    assertThat(coverage(next, id).reasons()).containsExactly(SourceProblem.MISSING);
  }

  @Test
  void eachStudentIsAnsweredAndAnUnknownStayIsNotHidden() {
    UUID absent = studentOf(allocated(room(1)));
    UUID id = resident(room);
    UUID other = residentToo(room);
    clock.set(hanoi(APR_1, 9));
    Set<UUID> both = Set.of(studentOf(id), absent);

    ResidencyFactsBatch march =
        facts.readFacts(both, hanoi(MAR_1, 0), hanoi(APR_1, 0), Map.of(stayOf(id), revision(id)));
    assertThat(march.coverage()).containsOnlyKeys(both);
    assertThat(march.coverage().values()).allMatch(Coverage::complete);
    assertThat(march.facts()).extracting(ResidencySegment::studentId).containsOnly(studentOf(id));

    for (UUID stray : List.of(UUID.randomUUID(), stayOf(other))) {
      ResidencyFactsBatch batch =
          facts.readFacts(both, hanoi(MAR_1, 0), hanoi(APR_1, 0), Map.of(stray, "1"));
      assertThat(batch.revisions()).doesNotContainKey(stray);
      assertThat(batch.coverage().values())
          .allSatisfy(c -> assertThat(c.reasons()).containsExactly(SourceProblem.MISSING));
    }

    assertThat(facts.readFacts(Set.of(), hanoi(MAR_1, 0), hanoi(APR_1, 0), Map.of()).coverage())
        .isEmpty();
    assertThatThrownBy(() -> facts.readFacts(both, hanoi(APR_1, 0), hanoi(APR_1, 0), Map.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private ResidencyFactsBatch read(
      UUID assignment, LocalDate from, LocalDate to, Map<UUID, String> expected) {
    return facts.readFacts(Set.of(studentOf(assignment)), hanoi(from, 0), hanoi(to, 0), expected);
  }

  private Coverage coverage(ResidencyFactsBatch batch, UUID assignment) {
    return batch.coverage().get(studentOf(assignment));
  }

  /** As 2.06 reads the segments: only CheckedIn is billable. */
  private static List<BillableNightPolicy.Night> nights(
      ResidencyFactsBatch batch, YearMonth month) {
    return new BillableNightPolicy(ZoneId.of("Asia/Ho_Chi_Minh"))
        .nights(
            month,
            batch.facts().stream()
                .map(s ->
                    new BillableNightPolicy.Stay(
                        s.studentId(),
                        s.roomId(),
                        s.from(),
                        s.toExclusive(),
                        s.status().equals("CheckedIn")))
                .toList());
  }

  /** A second resident since {@link #ARRIVAL}, allocated before the intake closed. */
  private UUID residentToo(UUID roomId) {
    clock.set(NOW);
    return resident(roomId);
  }

  private UUID stayOf(UUID assignment) {
    return (UUID) row(assignment).get("stay_id");
  }

  private String revision(UUID assignment) {
    return jdbc.queryForObject(
        "SELECT revision::text FROM residency_stay WHERE id = ?", String.class, stayOf(assignment));
  }
}
