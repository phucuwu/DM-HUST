package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageQueueCalculationHandler;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.domain.QueueEntry;
import vn.edu.hust.dmhust.modules.application.domain.QueueOrder;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T080: the retained queue calculations. */
class QueueCalculationIT extends ApplicationWebIT {

  private static final Instant CLOSED = NOW.minusSeconds(86_400);
  private static final Instant REVIEW_OPEN = NOW.plusSeconds(6 * 86_400);

  @Autowired private ManageQueueCalculationHandler calculations;
  @Autowired private AllocationQueue queue;

  private void runJob() {
    // One pass ranks every intake that is due: a ranked intake is not due again.
    while (calculations.rankDue(50) == 50) {
      // drain
    }
  }

  private List<Map<String, Object>> rows(UUID intake) {
    return jdbc.queryForList(
        "SELECT trigger, policy, calculated_at, entries::text AS entries FROM queue_calculation"
            + " WHERE intake_id = ? ORDER BY calculated_at, trigger",
        intake);
  }

  private List<QueueEntry> entries(Map<String, Object> row) {
    List<QueueEntry> entries = new ArrayList<>();
    for (JsonNode e : json.readTree((String) row.get("entries"))) {
      entries.add(
          new QueueEntry(
              UUID.fromString(e.get("applicationId").asText()),
              e.get("revision").asLong(),
              e.get("score").asInt(),
              Instant.parse(e.get("applicationTime").asText()),
              e.get("reference").asText()));
    }
    return entries;
  }

  private List<UUID> live(UUID intake) {
    return queue.rankedCandidates(NOW).stream()
        .filter(c -> c.intakeId().equals(intake))
        .map(AllocationQueue.RankedCandidate::applicationId)
        .toList();
  }

  private static List<UUID> ids(List<QueueEntry> entries) {
    return entries.stream().map(QueueEntry::applicationId).toList();
  }

  private UUID approved(UUID intake, int hardship) {
    Response s = submitted(eligibleStudent(), intake);
    assertThat(approve(s.id(), 1, 0, hardship).status()).isEqualTo(200);
    return s.id();
  }

  private void at(UUID application, Instant time) {
    jdbc.update(
        "UPDATE accommodation_application SET application_time = ? WHERE id = ?",
        Timestamp.from(time),
        application);
  }

  private long rankedAudits(UUID intake) {
    return count(
        "SELECT count(*) FROM audit_event WHERE event_type = 'INTAKE_RANKED' AND target_id = ?"
            + " AND actor_type = 'SYSTEM' AND domain = 'APPLICATION' AND actor_role = 'SYSTEM'",
        intake.toString());
  }

  @Test
  @Tag("AC-S2-F13-006-02")
  void theFirstRankingIsRecordedOnceWhenTheLastResultIsIn() {
    UUID intake = openIntake();
    UUID late = approved(intake, 0);
    UUID best = approved(intake, 1);
    at(late, NOW.minusSeconds(100));
    Response pending = submitted(eligibleStudent(), intake);
    closeWindow(intake, CLOSED, REVIEW_OPEN);

    runJob();
    assertThat(rows(intake)).as("one application still waits for review").isEmpty();

    assertThat(reject(pending.id(), 1, "Thiếu giấy tờ").status()).isEqualTo(200);
    runJob();
    runJob();

    List<Map<String, Object>> rows = rows(intake);
    assertThat(rows).hasSize(1);
    assertThat(rows.getFirst().get("trigger")).isEqualTo("INITIAL_RANKING");
    assertThat(rows.getFirst().get("policy")).isEqualTo("S2-APP-V1");
    assertThat(ids(entries(rows.getFirst()))).containsExactly(best, late).isEqualTo(live(intake));
    assertThat(rankedAudits(intake)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-006-02")
  void theFirstRankingIsRecordedAtTheReviewDeadlineAlsoWithoutCandidates() {
    UUID intake = openIntake();
    submitted(eligibleStudent(), intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW);

    runJob();
    runJob();

    List<Map<String, Object>> rows = rows(intake);
    assertThat(rows).hasSize(1);
    assertThat(entries(rows.getFirst())).isEmpty();
    assertThat(rankedAudits(intake)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-006-02")
  void anOpenOrFullyClosedIntakeIsNotRanked() {
    UUID open = openIntake();
    approved(open, 0);
    UUID over = openIntake();
    approved(over, 0);
    closeWindow(over, NOW.minusSeconds(30 * 86_400), NOW.minusSeconds(20 * 86_400));

    runJob();

    assertThat(rows(open)).isEmpty();
    assertThat(rows(over)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F13-006-05")
  void everyRetainedCalculationGivesItsOrderAgain() {
    UUID intake = openIntake();
    UUID a = approved(intake, 0);
    UUID b = approved(intake, 1);
    UUID c = approved(intake, 0);
    at(a, NOW.minusSeconds(10));
    at(c, NOW.minusSeconds(20));
    Response last = submitted(eligibleStudent(), intake);
    Appealed appealed = appealed(intake);
    closeWindow(intake, CLOSED, REVIEW_OPEN);

    assertThat(approve(last.id(), 1, 0, 1).status()).isEqualTo(200);
    runJob();
    assertThat(
            uphold(HousingPrincipals.ACCOMMODATION_STAFF.auth(), appealed.appeal(), 0, 0).status())
        .isEqualTo(200);

    List<Map<String, Object>> rows = rows(intake);
    assertThat(rows)
        .extracting(r -> r.get("trigger"))
        .containsExactlyInAnyOrder("REVIEW_DECISION", "INITIAL_RANKING", "APPEAL_UPHELD");
    for (Map<String, Object> row : rows) {
      List<QueueEntry> stored = entries(row);
      List<QueueEntry> shuffled = new ArrayList<>(stored);
      Collections.reverse(shuffled);
      assertThat(QueueOrder.rank(shuffled)).isEqualTo(stored);
      boolean afterAppeal = row.get("trigger").equals("APPEAL_UPHELD");
      List<UUID> expected = new ArrayList<>(List.of(b, last.id(), c, a));
      if (afterAppeal) {
        expected.add(appealed.application());
        assertThat(live(intake)).isEqualTo(expected);
      }
      assertThat(ids(stored)).isEqualTo(expected);
    }
  }

  @Test
  @Tag("AC-S2-F13-006-05")
  void anApprovalBeforeTheFirstRankingRecordsNothing() {
    UUID intake = openIntake();
    approved(intake, 1);

    assertThat(rows(intake)).isEmpty();
  }
}
