package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/**
 * S2-F13 T079: the shared ranked queue. Other tests share the database, so each test checks the
 * relative order of its own applications in the whole queue.
 */
class AllocationQueueIT extends ApplicationWebIT {

  @Autowired private AllocationQueue contract;

  /** Every queue entry, all pages, in queue order. */
  private List<JsonNode> queue() {
    List<JsonNode> all = new ArrayList<>();
    for (int page = 0; ; page++) {
      Response r = asStaff(HttpMethod.GET, "/api/allocation-queue?size=100&page=" + page, null);
      assertThat(r.status()).isEqualTo(200);
      JsonNode items = r.data().get("items");
      items.forEach(all::add);
      if (items.size() < 100) {
        return all;
      }
    }
  }

  /** The ids of {@code mine} in queue order. */
  private List<UUID> order(UUID... mine) {
    List<UUID> wanted = List.of(mine);
    return queue().stream()
        .map(e -> UUID.fromString(e.get("applicationId").asText()))
        .filter(wanted::contains)
        .toList();
  }

  private Map<UUID, JsonNode> entries() {
    return queue().stream()
        .collect(Collectors.toMap(e -> UUID.fromString(e.get("applicationId").asText()), e -> e));
  }

  /** An approved application of a new eligible student with the given hardship point. */
  private UUID approved(UUID intake, int hardship) {
    Response s = submitted(eligibleStudent(), intake);
    assertThat(approve(s.id(), revision(s), 0, hardship).status()).isEqualTo(200);
    return s.id();
  }

  /** Closes the window a week ago and the review deadline a day ago: the intake is ranked. */
  private void ranked(UUID intake) {
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void oneListOrderedByScoreThenTimeThenReference() {
    UUID intake = openIntake();
    UUID first = approved(intake, 0);
    UUID best = approved(intake, 1);
    UUID last = approved(intake, 0);
    ranked(intake);

    assertThat(order(first, best, last)).containsExactly(best, first, last);
    List<JsonNode> all = queue();
    for (int i = 0; i < all.size(); i++) {
      assertThat(all.get(i).get("position").asInt()).isEqualTo(i + 1);
    }
    JsonNode top = entries().get(best);
    assertThat(top.get("score").asInt()).isEqualTo(1);
    assertThat(top.get("intakeId").asText()).isEqualTo(intake.toString());
    assertThat(top.get("revision").asLong()).isEqualTo(2);
    assertThat(top.get("blocked").isNull()).isTrue();
  }

  @Test
  @Tag("AC-S2-F13-006-02")
  void anIntakeIsRankedOnlyWhenEveryTimelyApplicationHasAResult() {
    UUID intake = openIntake();
    UUID approved = approved(intake, 0);
    Response pending = submitted(eligibleStudent(), intake);
    closeWindow(intake, NOW.minusSeconds(86_400), NOW.plusSeconds(6 * 86_400));

    assertThat(order(approved)).isEmpty();

    assertThat(reject(pending.id(), revision(pending), "Thiếu giấy tờ").status()).isEqualTo(200);
    assertThat(order(approved)).containsExactly(approved);
  }

  @Test
  @Tag("AC-S2-F13-006-02")
  void anIntakeIsRankedAtItsReviewDeadlineEvenWithUnreviewedApplications() {
    UUID intake = openIntake();
    UUID approved = approved(intake, 0);
    submitted(eligibleStudent(), intake);
    ranked(intake);

    assertThat(order(approved)).containsExactly(approved);
  }

  @Test
  @Tag("AC-S2-F13-006-03")
  void onlyApprovedUnallocatedApplicationsAreListedAndTheOthersKeepTheirOrder() {
    UUID intake = openIntake();
    UUID a = approved(intake, 1);
    UUID b = approved(intake, 0);
    UUID c = approved(intake, 0);
    Student editor = eligibleStudent();
    Response edited = submitted(editor, intake);
    approve(edited.id(), 1, 0, 1);
    assertThat(edit(editor, edited.id(), editJson(2, STAY_START, STAY_END)).status())
        .isEqualTo(200);
    Student leaver = eligibleStudent();
    Response withdrawn = submitted(leaver, intake);
    approve(withdrawn.id(), 1, 0, 1);
    assertThat(withdraw(leaver, withdrawn.id(), 2, null).status()).isEqualTo(200);
    Response rejected = submitted(eligibleStudent(), intake);
    reject(rejected.id(), 1, "Thiếu giấy tờ");
    UUID allocated = approved(intake, 1);
    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(60)),
        allocated);
    ranked(intake);

    assertThat(order(a, b, c, edited.id(), withdrawn.id(), rejected.id(), allocated))
        .containsExactly(a, b, c);
  }

  @Test
  @Tag("AC-S2-F13-006-06")
  void candidatesLeaveExactlyAtTheirIntakesAllocationClose() {
    UUID intake = openIntake();
    UUID candidate = approved(intake, 0);
    ranked(intake);

    setAllocationClose(intake, NOW.plusSeconds(1));
    assertThat(order(candidate)).containsExactly(candidate);
    assertThat(entries().get(candidate).get("allocationClosesAt").asText())
        .isEqualTo(NOW.plusSeconds(1).toString());

    setAllocationClose(intake, NOW);
    assertThat(order(candidate)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void aCandidateNoLongerStudyingOrInactiveKeepsTheirPositionAsBlocked() {
    UUID intake = openIntake();
    Student leaving = eligibleStudent();
    Response onLeave = submitted(leaving, intake);
    approve(onLeave.id(), 1, 0, 1);
    Student off = eligibleStudent();
    Response inactive = submitted(off, intake);
    approve(inactive.id(), 1, 0, 1);
    UUID fine = approved(intake, 0);
    ranked(intake);
    setEnrollment(leaving.id(), "ON_LEAVE");
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(60)),
        off.id());

    assertThat(order(onLeave.id(), inactive.id(), fine))
        .containsExactly(onLeave.id(), inactive.id(), fine);
    Map<UUID, JsonNode> e = entries();
    assertThat(e.get(onLeave.id()).get("blocked").asText()).isEqualTo("NOT_STUDYING");
    assertThat(e.get(inactive.id()).get("blocked").asText()).isEqualTo("ACCOUNT_INACTIVE");
    assertThat(e.get(fine).get("blocked").isNull()).isTrue();
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void theOrderWithoutEligibilityHasTheSameCandidatesInTheSamePositions() {
    UUID intake = openIntake();
    Student leaving = eligibleStudent();
    Response onLeave = submitted(leaving, intake);
    approve(onLeave.id(), 1, 0, 1);
    approved(intake, 0);
    ranked(intake);
    setEnrollment(leaving.id(), "ON_LEAVE");

    List<RankedCandidate> full = contract.rankedCandidates(NOW);

    assertThat(full).anyMatch(c -> c.blocked().isPresent());
    assertThat(contract.rankedOrder(NOW))
        .allMatch(c -> c.blocked().isEmpty())
        .usingRecursiveFieldByFieldElementComparatorIgnoringFields("blocked")
        .isEqualTo(full);
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  @Tag("AC-S2-F13-006-03")
  void theCandidatesAboveOneAreThoseTheWholeQueueListsBeforeIt() {
    UUID intake = openIntake();
    approved(intake, 1);
    UUID early = approved(intake, 0);
    UUID late = approved(intake, 1);
    UUID last = approved(intake, 0);
    // The same instant, so the reference alone orders these two.
    jdbc.update(
        "UPDATE accommodation_application SET application_time = (SELECT application_time FROM"
            + " accommodation_application WHERE id = ?) WHERE id = ?",
        early,
        last);
    UUID pending = submitted(eligibleStudent(), intake).id();
    ranked(intake);
    List<RankedCandidate> queue = contract.rankedOrder(NOW);
    assertThat(queue).extracting(RankedCandidate::applicationId).contains(early, late, last);

    for (int i = 0; i < queue.size(); i++) {
      RankedCandidate candidate = queue.get(i);
      assertThat(contract.rankedAbove(NOW, candidate)).isEqualTo(queue.subList(0, i));
      assertThat(contract.queued(NOW, candidate.applicationId()))
          .get()
          .usingRecursiveComparison()
          .ignoringFields("position")
          .isEqualTo(candidate);
    }

    // As in an allocation: the claimed candidate has left the queue, those above it have not.
    RankedCandidate claimed = queue.getLast();
    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = ? WHERE id = ?",
        Timestamp.from(NOW),
        claimed.applicationId());
    assertThat(contract.queued(NOW, claimed.applicationId())).isEmpty();
    assertThat(contract.rankedAbove(NOW, claimed)).isEqualTo(queue.subList(0, queue.size() - 1));
    assertThat(contract.queued(NOW, pending)).as("not approved").isEmpty();
    assertThat(contract.queued(NOW, UUID.randomUUID())).isEmpty();
    setAllocationClose(intake, NOW);
    assertThat(contract.queued(NOW, early)).as("allocation has closed").isEmpty();
  }

  @Test
  @Tag("AC-S2-F13-006-04")
  void noRouteChangesAPositionAndTheOrderCannotBeChanged() {
    for (HttpMethod method :
        List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
      assertThat(asStaff(method, "/api/allocation-queue", "{\"position\":1}").status())
          .as(method.name())
          .isIn(404, 405);
    }
    assertThat(asStaff(HttpMethod.PUT, "/api/allocation-queue/" + UUID.randomUUID(), "{}").status())
        .isIn(404, 405);
    Response sorted = asStaff(HttpMethod.GET, "/api/allocation-queue?sort=score,asc", null);
    assertThat(sorted.status()).isEqualTo(400);
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void anEntryCarriesNoProfileData() {
    UUID intake = openIntake();
    UUID candidate = approved(intake, 0);
    ranked(intake);

    assertThat(entries().get(candidate).propertyNames())
        .containsExactlyInAnyOrder(
            "position",
            "applicationId",
            "reference",
            "revision",
            "intakeId",
            "score",
            "applicationTime",
            "stayStart",
            "stayEnd",
            "preferences",
            "allocationClosesAt",
            "blocked");
  }

  private void setAllocationClose(UUID intake, Instant at) {
    jdbc.update(
        "UPDATE intake SET allocation_closes_at = ? WHERE id = ?", Timestamp.from(at), intake);
  }
}
