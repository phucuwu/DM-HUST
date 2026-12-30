package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.application.support.Race;

/** S2-F13 T117: a change to the student's profile files after an approval. */
class EvidenceChangeIT extends ApplicationWebIT {

  private static final Instant EARLIER = NOW.minusSeconds(5 * 86_400);

  @Test
  @Tag("AC-S2-F13-005-04")
  void aReplacedFileSendsTheApprovalBackToReviewAndKeepsTheDecision() {
    Student student = studentWithoutFiles();
    UUID used = addFile(student.id(), "hardship", EARLIER);
    UUID id = approvedClaimingHardship(student, openIntake(), 1);

    assertThat(upload(student, "hardship").status()).isEqualTo(201);

    var application = staffRead(id).data();
    assertThat(application.get("status").asText()).isEqualTo("UNDER_REVIEW");
    assertThat(application.get("applicationTime").asText()).isEqualTo(NOW.toString());
    assertThat(application.get("submittedAt").asText()).isEqualTo(EARLIER.toString());
    // 1 submitted, 2 approved, 3 returned
    assertThat(application.get("revision").asLong()).isEqualTo(3);
    assertThat(application.get("revisions")).hasSize(2);
    assertThat(application.get("reviews")).hasSize(1);
    var review = application.get("reviews").get(0);
    assertThat(review.get("result").asText()).isEqualTo("APPROVED");
    assertThat(review.get("revision").asLong()).isEqualTo(1);
    assertThat(review.get("evidenceRefs").get(0).get("fileId").asText()).isEqualTo(used.toString());
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE target_id = ?"
                    + " AND event_type = 'APPLICATION_RETURNED_TO_REVIEW' AND actor_type = 'SYSTEM'",
                id.toString()))
        .isEqualTo(1);
    assertThat(approve(id, 3, 0, 1).status()).as("staff review it again").isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-005-04")
  void aRemovedFileAndANewSlotOfAClaimedCategoryCountToo() {
    Student removes = eligibleStudent();
    UUID first = approvedClaimingHardship(removes, openIntake(), 0);
    Student adds = eligibleStudent();
    UUID second = approvedClaimingHardship(adds, openIntake(), 0);

    assertThat(
            call(
                    HttpMethod.POST,
                    "/api/me/profile/evidence-files/hardship/remove",
                    null,
                    removes.auth())
                .status())
        .isEqualTo(204);
    assertThat(upload(adds, "hardship_2").status()).isEqualTo(201);

    assertThat(status(first)).isEqualTo("UNDER_REVIEW");
    assertThat(status(second)).isEqualTo("UNDER_REVIEW");
  }

  @Test
  @Tag("AC-S2-F13-005-04")
  void aFileOfAnUnclaimedCategoryOrARefusedUploadChangesNothing() {
    Student student = eligibleStudent();
    UUID id = approvedClaimingHardship(student, openIntake(), 0);
    String before = row(id);

    assertThat(upload(student, "disability").status()).isEqualTo(201);
    assertThat(upload(student, "portrait").status()).isEqualTo(201);
    assertThat(upload(student, "hardship", new byte[] {1, 2, 3}).status()).isEqualTo(400);

    assertThat(row(id)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F13-005-04")
  void onlyAnApprovedUnallocatedApplicationOfAnOpenWindowGoesBack() {
    Student waiting = eligibleStudent();
    UUID submitted = submitted(waiting, openIntake()).id();
    Student housed = eligibleStudent();
    UUID allocated = approvedClaimingHardship(housed, openIntake(), 0);
    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = ? WHERE id = ?",
        Timestamp.from(NOW),
        allocated);
    Student late = eligibleStudent();
    UUID intake = openIntake();
    UUID closed = approvedClaimingHardship(late, intake, 0);
    closeWindow(intake, NOW, NOW.plusSeconds(7 * 86_400));
    List<String> before = List.of(row(submitted), row(allocated), row(closed));

    for (Student student : List.of(waiting, housed, late)) {
      assertThat(upload(student, "hardship").status()).isEqualTo(201);
    }

    assertThat(List.of(row(submitted), row(allocated), row(closed))).isEqualTo(before);
  }

  /** An approval that commits never rests on a file that was already replaced. */
  @Test
  @Tag("AC-S2-F13-005-04")
  void anApprovalAndAFileChangeAtTheSameMomentNeverLeaveAStaleApproval() throws Exception {
    for (int round = 0; round < 5; round++) {
      Student student = studentWithoutFiles();
      UUID used = addFile(student.id(), "hardship", EARLIER);
      UUID id = submitted(student, openIntake()).id();

      List<Response> results =
          Race.run(
              List.of(() -> approve(id, 1, 0, 1, ref(used, 1)), () -> upload(student, "hardship")));

      assertThat(results.get(1).status()).isEqualTo(201);
      boolean approvedFirst = results.get(0).status() == 200;
      assertThat(results.get(0).status()).isIn(200, 400);
      assertThat(status(id)).isEqualTo(approvedFirst ? "UNDER_REVIEW" : "SUBMITTED");
      assertThat(reviews(id)).isEqualTo(approvedFirst ? 1 : 0);
    }
  }

  /** Submitted {@link #EARLIER} with a hardship claim, then approved. */
  private UUID approvedClaimingHardship(Student student, UUID intake, int point) {
    UUID id = submitted(student, intake).id();
    jdbc.update(
        "UPDATE accommodation_application SET submitted_at = ?, application_time = ? WHERE id = ?",
        Timestamp.from(EARLIER),
        Timestamp.from(EARLIER),
        id);
    assertThat(approve(id, 1, 0, point).status()).isEqualTo(200);
    return id;
  }

  private String row(UUID application) {
    return scalar(
        "SELECT status || ' ' || revision || ' ' || application_time FROM accommodation_application"
            + " WHERE id = ?",
        application);
  }
}
