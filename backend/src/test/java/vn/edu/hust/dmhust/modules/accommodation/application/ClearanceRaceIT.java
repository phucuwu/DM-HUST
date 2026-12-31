package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.accommodation.support.ClearanceIT;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;

/** S2-F14 T132: evaluation against the writes it can meet, on a real PostgreSQL. */
class ClearanceRaceIT extends ClearanceIT {

  private static final int REPETITIONS = 10;

  @Autowired private FinanceBillingGuard guard;

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F14-007-04")
  void anOpenStayNeverHasAFinalClearance() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = departed(room(1));
      UUID student = studentOf(id);
      UUID departure = event(id, "CHECKED_OUT");
      finance.answer(student);

      CompletableFuture.allOf(
              CompletableFuture.runAsync(() -> clearances.evaluate(student)),
              CompletableFuture.runAsync(() -> reverse(departure)))
          .join();

      assertThat(status(id)).as("repetition %d", i).isEqualTo("CHECKED_IN");
      assertThat(clearanceOf(id)).containsEntry("status", "VOID");
    }
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void anEvaluationWaitsForAChangeOfTheStayAndAsksForItsNewRevision() throws Exception {
    UUID id = departed(room);
    UUID stay = (UUID) row(id).get("stay_id");
    finance.answer(studentOf(id));

    whileHolding(
        () -> jdbc.update("UPDATE residency_stay SET revision = 41 WHERE id = ?", stay),
        () -> {
          clearances.evaluate(studentOf(id));
          return null;
        },
        () -> assertThat(finance.asked()).isEmpty());

    assertThat(finance.asked()).singleElement().extracting("revision").isEqualTo("41");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void anEvaluationWaitsForAChargeBeingPosted() throws Exception {
    UUID id = departed(room);
    UUID student = studentOf(id);
    finance.answer(student);

    whileHolding(
        () -> guard.lock(Set.of(student)),
        () -> {
          clearances.evaluate(student);
          return null;
        },
        () -> finance.answer(student, ReadinessBlock.POSITIVE_POSTED_BALANCE));

    assertThat(clearanceOf(id)).containsEntry("status", "PENDING");
  }

  @Test
  @Tag("AC-S2-F14-006-07")
  void twoPollersRaiseOneItem() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = cleared(room(1));
      finance.answer(studentOf(id), ReadinessBlock.POSITIVE_POSTED_BALANCE);
      finance.change(studentOf(id));

      CompletableFuture.allOf(
              CompletableFuture.runAsync(jobs::pollFinance),
              CompletableFuture.runAsync(jobs::pollFinance))
          .join();
      jobs.pollFinance();

      assertThat(itemsOf(id)).as("repetition %d", i).hasSize(1);
      assertThat(position()).isEqualTo(i + 1L);
    }
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F14-006-04")
  void aClearanceOpenedWhileItsEventIsPassedIsEvaluatedByTheSweep() throws Exception {
    finance.change(UUID.randomUUID());
    jobs.pollFinance();
    UUID id = resident(room);
    finance.answer(studentOf(id));
    finance.change(studentOf(id));

    // The poll has seen no clearance and waits to move the position when the departure commits.
    whileHolding(
        () -> jdbc.update("UPDATE finance_feed_checkpoint SET updated_at = now()"),
        () -> {
          jobs.pollFinance();
          return null;
        },
        () -> checkOut(id, null));

    assertThat(position()).isEqualTo(2);
    assertThat(clearanceOf(id))
        .containsEntry("status", "PENDING")
        .containsEntry("evaluated_at", null);

    jobs.sweepPending();
    assertThat(clearanceOf(id)).containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-08")
  void twoStaffResolveOneItemOnce() {
    UUID id = cleared(room);
    finance.answer(studentOf(id), ReadinessBlock.POSITIVE_POSTED_BALANCE);
    finance.change(studentOf(id));
    jobs.pollFinance();
    UUID item = (UUID) itemsOf(id).getFirst().get("id");

    List<CompletableFuture<Object>> both =
        List.of(
            CompletableFuture.supplyAsync(() -> resolved(item)),
            CompletableFuture.supplyAsync(() -> resolved(item)));

    assertThat(both.stream().map(CompletableFuture::join))
        .containsExactlyInAnyOrder("done", "CLEARANCE_REVIEW_ITEM_RESOLVED");
    assertThat(fixtures.auditRows("CLEARANCE_REVIEW_ITEM_RESOLVED", clearanceId(id), "SUCCESS"))
        .hasSize(1);
  }

  private Object resolved(UUID item) {
    try {
      asStaff(staff, () -> reviewItems.resolve(item, null));
      return "done";
    } catch (vn.edu.hust.dmhust.platform.error.DomainException refused) {
      return refused.code();
    }
  }

  @Autowired
  private vn.edu.hust.dmhust.modules.accommodation.application.clearance
          .ManageClearanceReviewItemHandler
      reviewItems;
}
