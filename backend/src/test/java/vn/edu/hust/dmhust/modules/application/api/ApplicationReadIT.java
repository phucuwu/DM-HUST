package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/**
 * S2-F13 T041 and T081: a student reads their own applications (US-S2-F13-003), with the queue
 * position while the application is in the shared queue.
 */
class ApplicationReadIT extends ApplicationWebIT {

  @Test
  @Tag("AC-S2-F13-003-01")
  void theListAndDetailShowTheStudentsApplications() {
    Student student = eligibleStudent();
    UUID older = submitted(student, openIntake()).id();
    jdbc.update(
        "UPDATE accommodation_application SET submitted_at = ?, application_time = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(3_600)),
        Timestamp.from(NOW.minusSeconds(3_600)),
        older);
    UUID newer = submitted(student, openIntake()).id();
    submitted(eligibleStudent(), openIntake());

    Response list = call(HttpMethod.GET, "/api/me/applications", null, student.auth());

    assertThat(list.status()).isEqualTo(200);
    JsonNode items = list.data().get("items");
    assertThat(items).hasSize(2);
    assertThat(items.get(0).get("id").asText()).isEqualTo(newer.toString());
    assertThat(items.get(1).get("id").asText()).isEqualTo(older.toString());

    JsonNode one = read(student, newer).data();
    assertThat(one.get("reference").asText()).startsWith("APP-");
    assertThat(one.get("intakeName").asText()).isNotBlank();
    assertThat(one.get("status").asText()).isEqualTo("SUBMITTED");
    assertThat(one.get("stayStart").asText()).isEqualTo(STAY_START.toString());
    assertThat(one.get("decision").isNull()).isTrue();
    assertThat(one.get("appeal").isNull()).isTrue();
    assertThat(one.get("queuePosition").isNull()).isTrue();
    assertThat(one.get("positionMayChange").asBoolean()).isTrue();
  }

  @Test
  @Tag("AC-S2-F13-003-01")
  void aDecisionShowsItsResultScoreAndReasonOnly() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    pendingAppeal(id);

    JsonNode one = read(student, id).data();

    assertThat(one.get("decision").get("result").asText()).isEqualTo("REJECTED");
    assertThat(one.get("decision").get("reason").asText()).isEqualTo("Thiếu giấy tờ");
    assertThat(one.get("decision").get("score").isNull()).isTrue();
    assertThat(one.get("decision").get("appealOpenUntil").isNull()).isFalse();
    assertThat(one.get("appeal").get("status").asText()).isEqualTo("PENDING");
    assertThat(one.toString()).doesNotContain("decidedBy", "evidence", "disabilityPoint");
  }

  @Test
  @Tag("AC-S2-F13-003-01")
  void theQueuePositionIsShownOnlyWhileTheApplicationIsInTheQueue() {
    UUID intake = openIntake();
    Student student = eligibleStudent();
    Response mine = submitted(student, intake);
    approve(mine.id(), revision(mine), 0, 1);
    Response waiting = submitted(eligibleStudent(), intake);
    closeWindow(intake, NOW.minusSeconds(86_400), NOW.plusSeconds(6 * 86_400));

    assertThat(read(student, mine.id()).data().get("queuePosition").isNull()).isTrue();

    reject(waiting.id(), revision(waiting), "Thiếu giấy tờ");
    JsonNode inQueue = read(student, mine.id()).data();
    int position = inQueue.get("queuePosition").asInt();
    assertThat(position).isPositive();
    Response queue = asStaff(HttpMethod.GET, "/api/allocation-queue?size=100", null);
    queue
        .data()
        .get("items")
        .forEach(e -> {
          if (e.get("applicationId").asText().equals(mine.id().toString())) {
            assertThat(e.get("position").asInt()).isEqualTo(position);
          }
        });
    JsonNode listed =
        call(HttpMethod.GET, "/api/me/applications", null, student.auth()).data().get("items");
    assertThat(listed.get(0).get("queuePosition").asInt()).isEqualTo(position);

    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(60)),
        mine.id());
    assertThat(read(student, mine.id()).data().get("queuePosition").isNull()).isTrue();
  }

  @Test
  @Tag("AC-S2-F13-003-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsApplicationAnswersAsAMissingOne() {
    Student owner = eligibleStudent();
    UUID id = submitted(owner, openIntake()).id();
    Student other = eligibleStudent();

    Response foreign = read(other, id);
    Response missing = read(other, UUID.randomUUID());

    assertThat(foreign.status()).isEqualTo(404);
    assertThat(foreign.body()).isEqualTo(missing.body());
    assertThat(call(HttpMethod.GET, "/api/me/applications", null, other.auth()).data().get("items"))
        .isEmpty();
    assertThat(withdraw(other, id, 1, null).status()).isEqualTo(404);
    assertThat(edit(other, id, editJson(1, STAY_START, STAY_END)).status()).isEqualTo(404);
    assertThat(read(owner, id).data().get("revision").asLong()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  @Tag("BR-AUTH-04")
  void staffCannotReadStudentApplications() {
    assertThat(
            call(
                    HttpMethod.GET,
                    "/api/me/applications",
                    null,
                    HousingPrincipals.ACCOMMODATION_STAFF.auth())
                .status())
        .isEqualTo(403);
  }
}
