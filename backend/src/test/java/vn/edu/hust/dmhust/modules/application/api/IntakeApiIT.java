package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.application.support.IntakeWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T016: the intake routes of contracts/http-api.md, as Accommodation Staff and Student. */
class IntakeApiIT extends IntakeWebIT {

  private String status(UUID id) {
    return scalar(
        "SELECT CASE WHEN cancelled_at IS NOT NULL THEN 'CANCELLED'"
            + " WHEN published_at IS NOT NULL THEN 'PUBLISHED' ELSE 'DRAFT' END"
            + " FROM intake WHERE id = ?",
        id);
  }

  private List<String> studentIntakeIds() {
    Response list = asStudent(HttpMethod.GET, "/api/me/intakes?size=100", null);
    assertThat(list.status()).isEqualTo(200);
    List<String> ids = new ArrayList<>();
    list.data().get("items").forEach(i -> ids.add(i.get("id").asText()));
    return ids;
  }

  @Test
  @Tag("AC-S2-F13-001-01")
  void anIncompleteIntakeIsNotPublishedAndACompleteOneIs() {
    int year = freshYear();
    Response created =
        createIntake(
            "{\"name\":\"Đợt chưa đủ\",\"opensAt\":\"" + vn(year, "06-01T08:00:00") + "\"}");
    assertThat(created.status()).isEqualTo(201);
    assertThat(created.data().get("status").asText()).isEqualTo("DRAFT");
    assertThat(created.data().get("rankingPolicy").asText()).isEqualTo("S2-APP-V1");
    UUID id = created.id();

    Response incomplete = publish(id, created.version());
    assertThat(incomplete.status()).isEqualTo(409);
    assertThat(incomplete.errorCode()).isEqualTo("INTAKE_INCOMPLETE");
    assertThat(status(id)).isEqualTo("DRAFT");

    Response completed =
        asStaff(
            HttpMethod.PATCH,
            "/api/intakes/" + id,
            withVersion(draftJson(year, "Đợt đủ", null), created.version()));
    assertThat(completed.status()).isEqualTo(200);
    Response published = publish(id, completed.version());
    assertThat(published.status()).isEqualTo(200);
    assertThat(published.data().get("status").asText()).isEqualTo("PUBLISHED");
    assertThat(published.data().get("publishedAt").asText()).isEqualTo(NOW.toString());

    Response read = asStaff(HttpMethod.GET, "/api/intakes/" + id, null);
    assertThat(read.data().get("name").asText()).isEqualTo("Đợt đủ");
    assertThat(read.data().get("documentRules").get("DISABILITY").get(0).asText())
        .isEqualTo("Giấy xác nhận khuyết tật");
  }

  @Test
  @Tag("AC-S2-F13-001-01")
  void datesOutOfOrderAreRefusedWith400AndNothingIsStored() {
    int year = freshYear();
    String backwards =
        "{\"name\":\"Đợt ngược\",\"opensAt\":\""
            + vn(year, "06-15T08:00:00")
            + "\",\"closesAt\":\""
            + vn(year, "06-01T08:00:00")
            + "\"}";
    long before = count("SELECT count(*) FROM intake");

    Response refused = createIntake(backwards);

    assertThat(refused.status()).isEqualTo(400);
    assertThat(refused.detailFields()).contains("closesAt");
    assertThat(count("SELECT count(*) FROM intake")).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F13-001-02")
  void aPublishedIntakeRefusesEveryChange() {
    UUID id = publishedIntake();
    long version = intakeVersion(id);
    String before = scalar("SELECT closes_at::text FROM intake WHERE id = ?", id);

    Response extend =
        asStaff(
            HttpMethod.PATCH,
            "/api/intakes/" + id,
            withVersion(draftJson(freshYear(), "Gia hạn", null), version));
    assertThat(extend.status()).isEqualTo(409);
    assertThat(extend.errorCode()).isEqualTo("INTAKE_PUBLISHED");
    Response again = publish(id, version);
    assertThat(again.status()).isEqualTo(409);
    assertThat(again.errorCode()).isEqualTo("INTAKE_PUBLISHED");
    assertThat(scalar("SELECT closes_at::text FROM intake WHERE id = ?", id)).isEqualTo(before);
    assertThat(intakeVersion(id)).isEqualTo(version);
  }

  @Test
  @Tag("AC-S2-F13-001-02")
  void aStaleVersionIsRefused() {
    UUID id = draftIntake(freshYear());
    long version = intakeVersion(id);

    Response stale = publish(id, version + 1);

    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.errorCode()).isEqualTo("INTAKE_VERSION_CHANGED");
    assertThat(status(id)).isEqualTo("DRAFT");
  }

  @Test
  @Tag("AC-S2-F13-001-04")
  void studentsSeePublishedNotCancelledIntakesWithTheirRules() {
    UUID draft = draftIntake(freshYear());
    UUID published = publishedIntake();
    UUID cancelled = publishedIntake();
    assertThat(cancel(cancelled, intakeVersion(cancelled)).status()).isEqualTo(200);

    List<String> ids = studentIntakeIds();

    assertThat(ids).contains(published.toString());
    assertThat(ids).doesNotContain(draft.toString(), cancelled.toString());
    Response list = asStudent(HttpMethod.GET, "/api/me/intakes?size=100", null);
    JsonNode item = null;
    for (JsonNode i : list.data().get("items")) {
      if (i.get("id").asText().equals(published.toString())) {
        item = i;
      }
    }
    assertThat(item).isNotNull();
    for (String field :
        List.of(
            "opensAt",
            "closesAt",
            "reviewDeadline",
            "stayStart",
            "stayEnd",
            "allocationClosesAt",
            "documentRules",
            "rankingPolicy",
            "eligibilityText")) {
      assertThat(item.get(field)).as(field).isNotNull();
      assertThat(item.get(field).isNull()).as(field).isFalse();
    }
    assertThat(item.has("version")).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-001-04")
  void theStudentListIsPaginated() {
    publishedIntake();
    publishedIntake();

    Response first = asStudent(HttpMethod.GET, "/api/me/intakes?page=0&size=1", null);
    assertThat(first.status()).isEqualTo(200);
    assertThat(first.data().get("items").size()).isEqualTo(1);
    assertThat(first.data().get("totalElements").asLong()).isGreaterThanOrEqualTo(2);
    Response second = asStudent(HttpMethod.GET, "/api/me/intakes?page=1&size=1", null);
    assertThat(second.data().get("items").get(0).get("id").asText())
        .isNotEqualTo(first.data().get("items").get(0).get("id").asText());

    assertThat(asStudent(HttpMethod.GET, "/api/me/intakes?size=101", null).status()).isEqualTo(400);
    Response defaults = asStudent(HttpMethod.GET, "/api/me/intakes", null);
    assertThat(defaults.data().get("size").asInt()).isEqualTo(20);
  }

  @Test
  @Tag("AC-S2-F13-001-05")
  void theReviewDeadlineIsGivenAsAnInstantOrADateOrDefaults() {
    int year = freshYear();
    Response instant =
        createIntake(
            draftJson(
                year, "Hạn giờ", "\"reviewDeadline\":\"" + vn(year, "06-20T12:00:00") + "\""));
    assertThat(instant.data().get("reviewDeadline").asText())
        .isEqualTo(vn(year, "06-20T12:00:00").toString());

    Response date =
        createIntake(draftJson(year, "Hạn ngày", "\"reviewDeadlineDate\":\"" + year + "-06-20\""));
    assertThat(date.data().get("reviewDeadline").asText())
        .isEqualTo(vn(year, "06-21T00:00:00").toString());

    int defaultYear = freshYear();
    UUID defaulted = draftIntake(defaultYear);
    Response published = publish(defaulted, intakeVersion(defaulted));
    assertThat(published.data().get("reviewDeadline").asText())
        .isEqualTo(vn(defaultYear, "06-23T00:00:00").toString());

    Response both =
        createIntake(
            draftJson(
                year,
                "Hai hạn",
                "\"reviewDeadline\":\""
                    + vn(year, "06-20T12:00:00")
                    + "\",\"reviewDeadlineDate\":\""
                    + year
                    + "-06-20\""));
    assertThat(both.status()).isEqualTo(400);
    Response beforeClosing =
        createIntake(
            draftJson(
                year, "Hạn sớm", "\"reviewDeadline\":\"" + vn(year, "06-15T17:00:00") + "\""));
    assertThat(beforeClosing.status()).isEqualTo(400);
    assertThat(beforeClosing.detailFields()).contains("reviewDeadline");
  }

  @Test
  @Tag("AC-S2-F13-001-06")
  void anIntakeOpeningAtOrBeforeAPublishedAllocationCloseIsRefused() {
    int year = freshYear();
    UUID first = draftIntake(year);
    assertThat(publish(first, intakeVersion(first)).status()).isEqualTo(200);
    // Opens exactly when the first intake's allocation closes.
    Response second =
        createIntake(
            intakeJson(
                "Trùng",
                vn(year, "07-15T17:00:00"),
                vn(year, "07-20T17:00:00"),
                vn(year, "08-20T17:00:00"),
                year,
                null));
    assertThat(second.status()).isEqualTo(201);

    Response refused = publish(second.id(), second.version());
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("INTAKE_WINDOW_OVERLAP");
    assertThat(status(second.id())).isEqualTo("DRAFT");

    // A cancelled intake no longer blocks the next one.
    assertThat(cancel(first, intakeVersion(first)).status()).isEqualTo(200);
    assertThat(publish(second.id(), intakeVersion(second.id())).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-001-06")
  void anIntakeOpeningAfterThePublishedAllocationCloseIsAccepted() {
    int year = freshYear();
    UUID first = draftIntake(year);
    assertThat(publish(first, intakeVersion(first)).status()).isEqualTo(200);
    Response next =
        createIntake(
            intakeJson(
                "Ngay sau",
                vn(year, "07-15T17:00:00").plusMillis(1),
                vn(year, "07-20T17:00:00"),
                vn(year, "08-20T17:00:00"),
                year,
                null));

    assertThat(publish(next.id(), next.version()).status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-001-07")
  void cancellationIsAllowedOnlyBeforeOpeningAndIsFinal() {
    UUID id = publishedIntake();
    Response cancelled = cancel(id, intakeVersion(id));
    assertThat(cancelled.status()).isEqualTo(200);
    assertThat(cancelled.data().get("status").asText()).isEqualTo("CANCELLED");
    assertThat(cancelled.data().get("cancelledAt").asText()).isEqualTo(NOW.toString());

    Response again = cancel(id, intakeVersion(id));
    assertThat(again.status()).isEqualTo(200);
    assertThat(again.body().get("message").asText()).isEqualTo("No change");
    assertThat(publish(id, intakeVersion(id)).errorCode()).isEqualTo("INTAKE_PUBLISHED");

    // A published intake that opened on 1 November 2026; the test clock is 21 November 2026.
    // It is inserted directly: under 001-06 the API would refuse to publish it after the
    // later intakes of this run.
    UUID opened = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO intake (id, name, opens_at, closes_at, stay_start, stay_end,"
            + " review_deadline, allocation_closes_at, document_rules, ranking_policy,"
            + " published_at, published_by, created_at, created_by, version)"
            + " VALUES (?, 'Đã mở', '2026-11-01T01:00:00Z', '2026-12-01T10:00:00Z',"
            + " '2027-01-01', '2027-06-30', '2026-12-09T00:00:00Z', '2026-12-20T10:00:00Z',"
            + " '{}'::jsonb, 'S2-APP-V1', '2026-10-01T01:00:00Z', ?, now(), ?, 0)",
        opened,
        HousingPrincipals.ACCOMMODATION_STAFF.accountId(),
        HousingPrincipals.ACCOMMODATION_STAFF.accountId());
    Response late = cancel(opened, 0);
    assertThat(late.status()).isEqualTo(409);
    assertThat(late.errorCode()).isEqualTo("INTAKE_ALREADY_OPEN");
    assertThat(status(opened)).isEqualTo("PUBLISHED");

    UUID unpublished = draftIntake(freshYear());
    Response notPublished = cancel(unpublished, intakeVersion(unpublished));
    assertThat(notPublished.errorCode()).isEqualTo("INTAKE_NOT_PUBLISHED");
  }
}
