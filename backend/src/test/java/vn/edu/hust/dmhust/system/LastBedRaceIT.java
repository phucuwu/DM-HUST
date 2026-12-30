package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.Race;
import vn.edu.hust.dmhust.system.Actor.Reply;

/**
 * TC-S3-F22-001-24 (task T015): one free bed, two approved and ranked applications, and two staff
 * members confirming both allocations at the same moment through {@code POST
 * /api/room-assignments}, each on its own thread with its own session (support {@link Race}). The
 * expected outcome is S2-F14's (AC-S2-F14-001-08): one assignment; the other request is refused
 * with {@code ROOM_CAPACITY_EXCEEDED} when it waited for the bed, or {@code CANDIDATE_OUT_OF_ORDER}
 * when it went first while the higher-ranked candidate still qualified. Every record is created
 * through routes; the database is only read.
 */
class LastBedRaceIT extends SystemIT {

  @Test
  @Tag("AC-S3-F22-001-06")
  void twoConcurrentAllocationsForTheLastBedLeaveExactlyOneAssignment() {
    // TC-S3-F22-001-24
    Timeline t = newTimeline();
    journey()
        .requireRoutes(
            JourneySupport.TC_24, new JourneySupport.Route("POST", "/api/room-assignments"));
    journey().moveClockTo(t.setUp());
    Actor manager = staff("race-manager", RoleCode.HOUSING_MANAGER);
    Actor first = staff("race-staff-1", RoleCode.ACCOMMODATION_STAFF);
    Actor second = staff("race-staff-2", RoleCode.ACCOMMODATION_STAFF);
    Housing housing = housing(manager, 1, 500_000);
    giveBuilding(second, first, housing.building());
    giveBuilding(first, second, housing.building());
    Actor higher = approvedStudent("race-a", first);
    Actor lower = approvedStudent("race-b", first);
    Reply evidence = uploadEvidence(higher, "hardship");
    assertThat(evidence.status()).as(evidence.toString()).isEqualTo(201);
    UUID intake = publishedIntake(first, t);

    journey().moveClockTo(t.inWindow());
    signInAgain(first, second, higher, lower);
    Reply a = apply(higher, intake, t, true);
    Reply b = apply(lower, intake, t, false);
    assertThat(a.status()).as(a.toString()).isEqualTo(201);
    assertThat(b.status()).as(b.toString()).isEqualTo(201);

    journey().moveClockTo(t.review());
    signInAgain(first, second);
    UUID appA = a.id("id");
    UUID appB = b.id("id");
    assertThat(
            approveApplication(
                    first,
                    appA,
                    first.get("/api/applications/" + appA).data().get("revision").asLong(),
                    evidence.id("fileId"),
                    1)
                .status())
        .isEqualTo(200);
    assertThat(
            approveApplication(
                    first,
                    appB,
                    first.get("/api/applications/" + appB).data().get("revision").asLong(),
                    null,
                    null)
                .status())
        .isEqualTo(200);

    journey().moveClockTo(t.allocation());
    signInAgain(first, second, lower);
    journey().runInitialRanking();
    Reply queue = candidates(first, housing.room());
    assertThat(queue.status()).as(queue.toString()).isEqualTo(200);
    JsonNode items = queue.data().get("items");
    assertThat(items).hasSize(2);
    assertThat(items.get(0).get("applicationId").asText()).isEqualTo(appA.toString());
    assertThat(items.get(1).get("applicationId").asText()).isEqualTo(appB.toString());
    long revA = items.get(0).get("applicationRevision").asLong();
    long revB = items.get(1).get("applicationRevision").asLong();

    ConcurrentLinkedQueue<Reply> answers = new ConcurrentLinkedQueue<>();
    Race.run(
        () -> answers.add(allocate(first, housing.room(), appA, revA)),
        () -> answers.add(allocate(second, housing.room(), appB, revB)));

    List<Reply> all = List.copyOf(answers);
    assertThat(all).hasSize(2);
    List<Reply> created = all.stream().filter(r -> r.status() == 201).toList();
    List<Reply> refused = all.stream().filter(r -> r.status() != 201).toList();
    assertThat(created).as("%s", all).hasSize(1);
    assertThat(created.getFirst().data().get("applicationId").asText())
        .as("the bed goes to the higher-ranked application")
        .isEqualTo(appA.toString());
    assertThat(refused.getFirst().status()).as("%s", refused).isEqualTo(409);
    assertThat(refused.getFirst().errorCode())
        .isIn("ROOM_CAPACITY_EXCEEDED", "CANDIDATE_OUT_OF_ORDER");

    assertThat(
            count(
                "SELECT count(*) FROM room_assignment WHERE room_id = ?"
                    + " AND status IN ('ALLOCATED', 'CHECKED_IN')",
                housing.room()))
        .as("exactly one assignment holds the room's only bed")
        .isEqualTo(1);
    assertThat(peak(housing.room())).as("capacity 1 is never exceeded").isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM room_assignment WHERE student_account_id = ?",
                lower.accountId()))
        .as("the other application is not allocated to the bed")
        .isZero();
    Reply own = lower.get("/api/me/applications/" + appB);
    assertThat(own.data().get("allocated").asBoolean()).isFalse();
    journey().pass(JourneySupport.TC_24);
  }

  /** The most assignments holding a bed of the room at one instant, counted by SQL alone. */
  private long peak(UUID roomId) {
    return count(
        "SELECT COALESCE(max(n), 0) FROM (SELECT (SELECT count(*) FROM room_assignment b"
            + " WHERE b.room_id = a.room_id AND b.status IN ('ALLOCATED', 'CHECKED_IN')"
            + " AND tstzrange(b.effective_start_at, b.reserved_until, '[)')"
            + " @> a.effective_start_at) AS n FROM room_assignment a WHERE a.room_id = ?) counts",
        roomId);
  }
}
