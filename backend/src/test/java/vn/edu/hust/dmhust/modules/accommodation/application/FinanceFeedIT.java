package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import vn.edu.hust.dmhust.modules.accommodation.support.ClearanceIT;
import vn.edu.hust.dmhust.modules.accommodation.support.FinancialReadinessDouble.Asked;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;

/** S2-F14 T130: Finance's changes reach the clearance through its feed. */
class FinanceFeedIT extends ClearanceIT {

  @Test
  @Tag("AC-S2-F14-006-04")
  void aPaymentClearsAPendingDepartureAtTheNextPoll() {
    UUID id = departed(room);
    finance.answer(studentOf(id), ReadinessBlock.POSITIVE_POSTED_BALANCE);
    finance.change(studentOf(id));
    jobs.pollFinance();
    assertThat(clearanceOf(id)).containsEntry("status", "PENDING");

    finance.answer(studentOf(id));
    finance.change(studentOf(id));
    jobs.pollFinance();

    Map<String, Object> cleared = clearanceOf(id);
    assertThat(cleared).containsEntry("status", "FINAL");
    assertThat(position()).isEqualTo(2);

    jdbc.update("DELETE FROM finance_feed_checkpoint");
    jobs.pollFinance();

    assertThat(clearanceOf(id)).as("read again").isEqualTo(cleared);
    assertThat(itemsOf(id)).isEmpty();
    assertThat(position()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F14-006-07")
  @Tag("AC-S2-F14-009-03")
  void aChangeAfterFinalRaisesOneItemAndReopensNothing() {
    UUID id = cleared(room);
    Map<String, Object> before = clearanceOf(id);
    finance.change(studentOf(id));
    jobs.pollFinance();
    assertThat(itemsOf(id)).as("nothing blocks").isEmpty();

    finance.answer(
        studentOf(id),
        ReadinessBlock.POSITIVE_POSTED_BALANCE,
        ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
    UUID event = finance.change(studentOf(id));
    jobs.pollFinance();

    assertThat(itemsOf(id))
        .singleElement()
        .satisfies(item ->
            assertThat(item)
                .containsEntry("finance_event_id", event)
                .containsEntry(
                    "blocks", "[\"POSITIVE_POSTED_BALANCE\", \"UNRESOLVED_FINAL_CHARGES\"]")
                .containsEntry("resolved_at", null));
    assertThat(clearanceOf(id)).as("still final").isEqualTo(before);
    assertThat(fixtures.auditRows("CLEARANCE_REVIEW_ITEM_RAISED", clearanceId(id), "SUCCESS"))
        .hasSize(1);

    jdbc.update("DELETE FROM finance_feed_checkpoint");
    jobs.pollFinance();
    assertThat(itemsOf(id)).as("the same events again").hasSize(1);
  }

  @Test
  @Tag("AC-S2-F14-006-07")
  void aResolvedEventRaisesNoSecondItemButALaterChangeDoes() {
    UUID id = cleared(room);
    finance.answer(studentOf(id), ReadinessBlock.POSITIVE_POSTED_BALANCE);
    UUID first = finance.change(studentOf(id));
    jobs.pollFinance();
    finance.change(studentOf(id));
    jobs.pollFinance();
    assertThat(itemsOf(id)).as("one open item at a time (Q17-BA-1)").hasSize(1);
    jdbc.update(
        "UPDATE clearance_review_item SET resolved_at = now(), resolved_by = ?"
            + " WHERE clearance_id = ?",
        staff,
        clearanceId(id));
    jdbc.update("UPDATE finance_feed_checkpoint SET position = 2");

    UUID third = finance.change(studentOf(id));
    jobs.pollFinance();

    assertThat(itemsOf(id))
        .extracting(i -> i.get("finance_event_id"))
        .containsExactlyInAnyOrder(first, third);
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aStudentWithoutAClearanceOnlyMovesThePosition() {
    UUID resident = resident(room);
    Map<String, Object> before = state();
    finance.change(studentOf(resident));
    finance.change(UUID.randomUUID());

    jobs.pollFinance();

    assertThat(position()).isEqualTo(2);
    assertThat(state()).isEqualTo(before);
    assertThat(finance.asked()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aFailedEventIsReadAgain() {
    UUID id = departed(room);
    finance.answer(studentOf(id));
    finance.change(studentOf(id));
    finance.failing(true);

    jobs.pollFinance();

    assertThat(position()).isZero();
    assertThat(clearanceOf(id)).containsEntry("status", "PENDING");

    finance.failing(false);
    jobs.pollFinance();
    assertThat(position()).isEqualTo(1);
    assertThat(clearanceOf(id)).containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aRefusedQuestionKeepsTheClearancePendingAndMovesTheFeedOn() {
    UUID refused = departed(room);
    clock.set(NOW);
    UUID other = departed(room(1));
    finance.answer(studentOf(other));
    finance.change(studentOf(refused));
    finance.refusing(true);

    jobs.pollFinance();

    assertThat(position()).as("the refused event is not read again").isEqualTo(1);
    assertThat(clearanceOf(refused))
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"FINANCE_INCOMPLETE\"]")
        .containsEntry("finance_student_revision", 0L);
    assertThat(clearanceOf(refused).get("evaluated_at")).as("the sweep waits").isNotNull();
    assertThat(clearances.due()).doesNotContain(studentOf(refused));

    finance.refusing(false);
    finance.change(studentOf(other));
    jobs.pollFinance();
    assertThat(position()).as("the refusal holds up no one").isEqualTo(2);
    assertThat(clearanceOf(other)).containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aRefusalWrappedByARepositoryMovesTheFeedOnButAnyOtherMisuseDoesNot() {
    UUID id = departed(room);
    finance.change(studentOf(id));
    finance.refusingWith(
        new InvalidDataAccessApiUsageException("misuse", new IllegalStateException("a defect")));
    jobs.pollFinance();
    assertThat(position()).as("a failure is read again").isZero();

    finance.refusingWith(
        new InvalidDataAccessApiUsageException(
            "wrapped", new IllegalArgumentException("Reference exceeds the committed head")));
    jobs.pollFinance();

    assertThat(position()).isEqualTo(1);
    assertThat(clearanceOf(id))
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"FINANCE_INCOMPLETE\"]");
  }

  @Test
  @Tag("AC-S2-F14-006-07")
  void aRefusalAfterFinalRaisesACautiousReviewItem() {
    UUID id = cleared(room);
    Map<String, Object> before = clearanceOf(id);
    finance.refusing(true);
    UUID event = finance.change(studentOf(id));

    jobs.pollFinance();

    assertThat(itemsOf(id))
        .as("no answer from Finance proves nothing, so staff are asked to look")
        .singleElement()
        .satisfies(item ->
            assertThat(item)
                .containsEntry("finance_event_id", event)
                .containsEntry("blocks", "[\"FINANCE_INCOMPLETE\"]"));
    assertThat(clearanceOf(id)).as("still final").isEqualTo(before);
    assertThat(position()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  @Tag("AC-S2-F14-006-07")
  void aLongBacklogIsHandledInOrderAndNeverPassesAFailedEvent() {
    UUID pending = departed(room);
    clock.set(NOW);
    UUID cleared = cleared(room(1));
    finance.answer(studentOf(pending));
    finance.answer(studentOf(cleared), ReadinessBlock.POSITIVE_POSTED_BALANCE);
    changesOfOthers(250);
    finance.change(studentOf(pending));
    changesOfOthers(130);
    UUID charge = finance.change(studentOf(cleared));
    changesOfOthers(20);
    int asked = finance.asked().size();
    finance.failing(true);

    jobs.pollFinance();

    assertThat(position()).as("up to the event that failed").isEqualTo(250);
    assertThat(clearanceOf(pending)).containsEntry("status", "PENDING");

    finance.failing(false);
    jobs.pollFinance();

    assertThat(position()).as("one run reaches the end").isEqualTo(402);
    assertThat(clearanceOf(pending)).containsEntry("status", "FINAL");
    assertThat(itemsOf(cleared))
        .singleElement()
        .satisfies(item -> assertThat(item).containsEntry("finance_event_id", charge));
    assertThat(finance.asked().stream().skip(asked).map(Asked::student))
        .containsExactly(studentOf(pending), studentOf(cleared));
  }

  private void changesOfOthers(int count) {
    for (int i = 0; i < count; i++) {
      finance.change(UUID.randomUUID());
    }
  }
}
