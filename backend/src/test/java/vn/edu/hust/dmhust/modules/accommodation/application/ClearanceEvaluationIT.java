package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.support.ClearanceIT;
import vn.edu.hust.dmhust.modules.accommodation.support.FinancialReadinessDouble.Asked;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;

/** S2-F14 T128: a clearance follows Finance's answer and finalizes by itself. */
class ClearanceEvaluationIT extends ClearanceIT {

  @Test
  @Tag("AC-S2-F14-006-02")
  @Tag("AC-S2-F14-006-03")
  void everyBlockKeepsTheClearancePendingAndIsStored() {
    for (ReadinessBlock block : ReadinessBlock.values()) {
      clock.set(NOW);
      UUID id = departed(room(1));
      Map<String, Object> departure = row(id);
      finance.answer(studentOf(id), block);

      clearances.evaluate(studentOf(id));

      Map<String, Object> clearance = clearanceOf(id);
      assertThat(clearance).containsEntry("status", "PENDING").containsEntry("finalized_at", null);
      assertThat(clearance.get("blocks")).isEqualTo("[\"" + block + "\"]");
      assertThat(clearance.get("finance_reference_at")).isEqualTo(Timestamp.from(ARRIVAL));
      assertThat(row(id)).as("the departure").isEqualTo(departure);
      assertThat(fixtures.auditRows("CLEARANCE_FINALIZED", clearanceId(id), "SUCCESS")).isEmpty();
    }
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F14-009-03")
  void aReadyStudentIsClearedWithoutStaff() {
    UUID id = departed(room);
    Map<String, Object> departure = row(id);
    long ledger = count("finance_ledger_event");
    long outcomes = count("assignment_outcome");
    clock.set(ARRIVAL.plus(Duration.ofDays(1)));
    finance.answer(studentOf(id));

    clearances.evaluate(studentOf(id));

    Map<String, Object> clearance = clearanceOf(id);
    assertThat(clearance)
        .containsEntry("status", "FINAL")
        .containsEntry("blocks", "[]")
        .containsEntry("finalized_at", Timestamp.from(ARRIVAL.plus(Duration.ofDays(1))))
        .containsEntry("opened_at", Timestamp.from(ARRIVAL))
        .containsEntry("updated_by", null);
    assertThat(row(id)).isEqualTo(departure);
    assertThat(count("finance_ledger_event")).isEqualTo(ledger);
    assertThat(count("assignment_outcome")).isEqualTo(outcomes);
    assertThat(fixtures.auditRows("CLEARANCE_FINALIZED", clearanceId(id), "SUCCESS"))
        .singleElement()
        .satisfies(audit ->
            assertThat(audit)
                .containsEntry("actor_type", "SYSTEM")
                .containsEntry("actor_account_id", null)
                .containsEntry("target_type", "CLEARANCE")
                .containsEntry("domain", "RESIDENCY"));

    clearances.evaluate(studentOf(id));

    assertThat(clearanceOf(id)).as("evaluated once more").isEqualTo(clearance);
    assertThat(fixtures.auditRows("CLEARANCE_FINALIZED", clearanceId(id), "SUCCESS")).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void anAnswerForAnotherStayRevisionClearsNothing() {
    UUID id = departed(room);
    finance.answer(studentOf(id));
    finance.coverOnly("1");

    clearances.evaluate(studentOf(id));

    assertThat(finance.asked())
        .containsExactly(
            new Asked(
                studentOf(id),
                (UUID) row(id).get("stay_id"),
                jdbc.queryForObject(
                    "SELECT revision::text FROM residency_stay WHERE id = ?",
                    String.class,
                    row(id).get("stay_id")),
                hanoi(FEB_1, 0),
                ARRIVAL));
    assertThat(clearanceOf(id))
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"FINANCE_INCOMPLETE\"]");
  }

  @Test
  @Tag("AC-S2-F14-006-02")
  void aStayThatEndedAsItBeganStaysPendingAndHoldsUpNoOne() {
    UUID id = allocated(room);
    clock.set(hanoi(FEB_1, 0));
    checkIn(id, null);
    checkOut(id, null);
    finance.answer(studentOf(id));
    finance.change(studentOf(id));

    jobs.pollFinance();

    assertThat(finance.asked()).as("Finance refuses a stay without residency").isEmpty();
    assertThat(clearanceOf(id))
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"FINANCE_INCOMPLETE\"]");
    assertThat(position()).as("the feed goes on").isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-006-02")
  void aFinanceFailureChangesNothing() {
    UUID id = departed(room);
    Map<String, Object> before = state();
    finance.failing(true);

    assertThatThrownBy(() -> clearances.evaluate(studentOf(id)))
        .isInstanceOf(IllegalStateException.class);
    jobs.sweepPending();

    assertThat(state()).isEqualTo(before);

    finance.failing(false);
    finance.answer(studentOf(id));
    jobs.sweepPending();
    assertThat(clearanceOf(id)).as("retried").containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void eachStayOfAStudentIsEvaluatedOnItsOwn() {
    UUID student = studying();
    UUID first = allocated(room, student, FEB_1, JUN_30);
    UUID second = allocated(room, student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(first, null);
    checkOut(first, null);
    finance.answer(student);
    clearances.evaluate(student);
    Map<String, Object> done = clearanceOf(first);
    clock.set(hanoi(JUL_1, 9));
    checkIn(second, null);
    checkOut(second, null);
    finance.answer(student, ReadinessBlock.POSITIVE_POSTED_BALANCE);

    clearances.evaluate(student);

    assertThat(clearanceOf(first)).as("already final").isEqualTo(done);
    assertThat(itemsOf(first)).as("no finance change was handled").isEmpty();
    assertThat(clearanceOf(second)).containsEntry("status", "PENDING");
    assertThat(finance.asked().getLast().stay()).isEqualTo(row(second).get("stay_id"));
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void theSweepClearsADepartureThatNoFinanceEventFollows() {
    UUID id = departed(room);
    clock.set(NOW);
    UUID blocked = departed(room(1));
    finance.answer(studentOf(id));

    jobs.sweepPending();

    assertThat(clearanceOf(id)).containsEntry("status", "FINAL");
    assertThat(clearanceOf(blocked)).containsEntry("status", "PENDING");
    List<Asked> asked = finance.asked();
    jobs.sweepPending();
    assertThat(finance.asked()).as("evaluated a moment ago").isEqualTo(asked);
    clock.set(clock.instant().plus(Duration.ofHours(2)));
    jobs.sweepPending();
    assertThat(finance.asked()).as("evaluated again later").hasSize(asked.size() + 1);
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void theSweepListsEveryoneNeverEvaluatedBeforeThoseThatStayBlocked() {
    UUID departed = departed(room);
    clearances.evaluate(studentOf(departed));
    clock.set(clock.instant().plus(Duration.ofHours(2)));
    for (int i = 0; i < 120; i++) {
      jdbc.update(
          "WITH stay AS (INSERT INTO residency_stay"
              + " (id, student_account_id, status, opened_at, closed_at, created_at, updated_at)"
              + " VALUES (gen_random_uuid(), ?, 'CLOSED', now(), now(), now(), now())"
              + " RETURNING id)"
              + " INSERT INTO clearance"
              + " (id, stay_id, departure_event_id, status, opened_at, created_at, updated_at)"
              + " SELECT gen_random_uuid(), stay.id, ?, 'PENDING', now(), now(), now() FROM stay",
          fixtures.student(),
          event(departed, "CHECKED_OUT"));
    }

    assertThat(clearances.due())
        .hasSize(120)
        .doesNotHaveDuplicates()
        .doesNotContain(studentOf(departed));

    jdbc.update(
        "DELETE FROM clearance WHERE evaluated_at IS NULL AND id NOT IN"
            + " (SELECT id FROM clearance WHERE evaluated_at IS NULL LIMIT 20)");
    assertThat(clearances.due()).hasSize(21).last().isEqualTo(studentOf(departed));
  }
}
