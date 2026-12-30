package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T110: the profile files behind the priority points of a review. */
class ReviewEvidenceIT extends ApplicationWebIT {

  private static final Instant EARLIER = NOW.minusSeconds(5 * 86_400);

  @Test
  @Tag("AC-S2-F13-005-01")
  void theReviewStillNamesTheVersionsItUsedAfterTheyAreReplaced() {
    Student student = studentWithoutFiles();
    UUID used = addFile(student.id(), "hardship", EARLIER);
    UUID id = submitted(student, openIntake()).id();

    assertThat(approve(id, 1, 0, 1, ref(used, 1)).status()).isEqualTo(200);
    addFile(student.id(), "hardship", NOW);

    var review = staffRead(id).data().get("reviews").get(0);
    assertThat(review.get("result").asText()).isEqualTo("APPROVED");
    assertThat(review.get("decidedBy").asText()).isNotBlank();
    assertThat(review.get("decidedAt").asText()).isEqualTo(NOW.toString());
    assertThat(review.get("hardshipPoint").asInt()).isEqualTo(1);
    assertThat(review.get("evidenceRefs")).hasSize(1);
    assertThat(review.get("evidenceRefs").get(0).get("fileId").asText()).isEqualTo(used.toString());
    assertThat(review.get("evidenceRefs").get(0).get("version").asInt()).isEqualTo(1);
    assertThat(read(student, id).data().get("decision").get("result").asText())
        .isEqualTo("APPROVED");
  }

  @Test
  @Tag("AC-S2-F13-005-03")
  void eachSupportedCategoryGivesOnePointAndAnUnsupportedClaimGivesNone() {
    UUID intake = openIntake();
    Student both = studentWithoutFiles();
    UUID disability = addFile(both.id(), "disability", EARLIER);
    UUID hardship = addFile(both.id(), "hardship", EARLIER);
    UUID two = submit(both, claimsBoth(intake)).id();
    UUID one = submit(eligibleStudent(), claimsBoth(intake)).id();
    UUID none = submit(eligibleStudent(), claimsBoth(intake)).id();

    Response full = approve(two, 1, 1, 1, ref(disability, 1) + "," + ref(hardship, 1));
    assertThat(score(full)).isEqualTo(2);
    assertThat(score(approve(one, 1, 1, 0))).isEqualTo(1);
    Response zero = approve(none, 1, 0, 0);
    assertThat(score(zero)).isZero();
    assertThat(zero.data().get("status").asText())
        .as("an unsupported claim does not reject the application")
        .isEqualTo("APPROVED");
  }

  @Test
  @Tag("AC-S2-F13-005-03")
  void aPointNeedsAReferenceOfItsOwnCategory() {
    Student student = studentWithoutFiles();
    UUID disability = addFile(student.id(), "disability", EARLIER);
    addFile(student.id(), "hardship", EARLIER);
    UUID id = submit(student, claimsBoth(openIntake())).id();

    Response r = approve(id, 1, 1, 1, ref(disability, 1));

    assertThat(r.status()).isEqualTo(400);
    assertThat(r.detailFields()).containsExactly("hardshipPoint");
    assertThat(r.detailCodes()).containsExactly("EVIDENCE_REQUIRED");
    assertUndecided(id);
  }

  @Test
  @Tag("AC-S2-F13-005-05")
  void afterClosureOnlyFilesSavedBeforeTheClosingInstantCount() {
    UUID intake = openIntake();
    Student student = studentWithoutFiles();
    UUID before = addFile(student.id(), "hardship", NOW.minusSeconds(3 * 86_400));
    UUID id = submitted(student, intake).id();
    Instant closed = NOW.minusSeconds(86_400);
    UUID atClosing = addFile(student.id(), "hardship", closed);
    UUID after = addFile(student.id(), "hardship", NOW.minusSeconds(60));
    closeWindow(intake, closed, NOW.plusSeconds(86_400));

    assertRefused(approve(id, 1, 0, 1, ref(after, 3)));
    assertRefused(approve(id, 1, 0, 1, ref(atClosing, 2)));
    assertUndecided(id);
    assertThat(approve(id, 1, 0, 1, ref(before, 1)).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-005-05")
  void beforeClosureOnlyTheVersionsCurrentNowCount() {
    Student student = studentWithoutFiles();
    UUID old = addFile(student.id(), "hardship", EARLIER);
    UUID id = submitted(student, openIntake()).id();
    UUID current = addFile(student.id(), "hardship", NOW.minusSeconds(60));

    assertRefused(approve(id, 1, 0, 1, ref(old, 1)));
    assertUndecided(id);
    assertThat(approve(id, 1, 0, 1, ref(current, 2)).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-005-03")
  void aReferenceThatIsNotTheStudentsIsRefusedEvenWithoutAPoint() {
    Student other = studentWithoutFiles();
    UUID foreign = addFile(other.id(), "hardship", EARLIER);
    Student student = studentWithoutFiles();
    UUID own = addFile(student.id(), "hardship", EARLIER);
    UUID id = submitted(student, openIntake()).id();

    assertRefused(approve(id, 1, 0, 1, ref(own, 1) + "," + ref(foreign, 1)));
    assertRefused(approve(id, 1, 0, 0, ref(foreign, 1)));
    assertRefused(approve(id, 1, 0, 1, ref(own, 2)));
    assertUndecided(id);
  }

  private static String claimsBoth(UUID intake) {
    return submitJson(intake).replace("\"claimsDisability\":false", "\"claimsDisability\":true");
  }

  private static int score(Response r) {
    assertThat(r.status()).isEqualTo(200);
    return r.data().get("reviews").get(0).get("score").asInt();
  }

  private static void assertRefused(Response r) {
    assertThat(r.status()).isEqualTo(400);
    assertThat(r.detailFields()).containsExactly("evidenceRefs");
    assertThat(r.detailCodes()).containsExactly("NOT_CURRENT");
  }

  private void assertUndecided(UUID id) {
    assertThat(status(id)).isEqualTo("SUBMITTED");
    assertThat(reviews(id)).isZero();
  }
}
