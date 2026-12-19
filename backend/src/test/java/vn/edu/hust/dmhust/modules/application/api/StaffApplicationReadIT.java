package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T063: staff list and read applications. */
class StaffApplicationReadIT extends ApplicationWebIT {

  private List<String> ids(Response r) {
    List<String> ids = new ArrayList<>();
    r.data().get("items").forEach(i -> ids.add(i.get("id").asText()));
    return ids;
  }

  @Test
  void theListFiltersByIntakeAndStatusOldestFirst() {
    UUID intake = openIntake();
    Response first = submitted(eligibleStudent(), intake);
    Response second = submitted(eligibleStudent(), intake);
    Response elsewhere = submitted(eligibleStudent(), openIntake());
    reject(second.id(), 1, "Thiếu giấy tờ");

    Response all = asStaff(HttpMethod.GET, "/api/applications?intakeId=" + intake, null);
    assertThat(all.status()).isEqualTo(200);
    assertThat(ids(all)).containsExactly(first.id().toString(), second.id().toString());
    var item = all.data().get("items").get(0);
    assertThat(item.get("studentName").asText()).isEqualTo("Fixture Applicant");
    assertThat(item.get("reference").asText()).startsWith("APP-");

    Response rejected =
        asStaff(HttpMethod.GET, "/api/applications?intakeId=" + intake + "&status=REJECTED", null);
    assertThat(ids(rejected)).containsExactly(second.id().toString());
    assertThat(ids(all)).doesNotContain(elsewhere.id().toString());
    assertThat(asStaff(HttpMethod.GET, "/api/applications?status=NOPE", null).status())
        .isEqualTo(400);
  }

  @Test
  void theDetailShowsRevisionsReviewsAndTheAppeal() {
    Appealed a = appealed(openIntake());

    Response r = staffRead(a.application());

    assertThat(r.status()).isEqualTo(200);
    var d = r.data();
    assertThat(d.get("revisions")).hasSize(1);
    assertThat(d.get("revisions").get(0).get("revision").asLong()).isEqualTo(1);
    assertThat(d.get("reviews")).hasSize(1);
    assertThat(d.get("reviews").get(0).get("result").asText()).isEqualTo("REJECTED");
    assertThat(d.get("reviews").get(0).get("decidedBy").asText())
        .isEqualTo("a0000000-0000-4000-8000-000000000003");
    assertThat(d.get("appeal").get("id").asText()).isEqualTo(a.appeal().toString());
    assertThat(d.get("appeal").get("status").asText()).isEqualTo("PENDING");
  }
}
