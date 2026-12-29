package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T113: staff list and open the files of an application they review. */
class ReviewEvidenceReadIT extends ApplicationWebIT {

  private static final Instant EARLIER = NOW.minusSeconds(5 * 86_400);

  @Test
  @Tag("AC-S2-F13-005-03")
  void staffListAndOpenTheApplicantsFiles() throws Exception {
    Student student = studentWithoutFiles();
    UUID file = addFile(student.id(), "hardship", EARLIER);
    UUID id = submitted(student, openIntake()).id();

    Response list = asStaff(HttpMethod.GET, files(id), null);

    assertThat(list.status()).isEqualTo(200);
    assertThat(list.data()).hasSize(1);
    var one = list.data().get(0);
    assertThat(one.get("fileId").asText()).isEqualTo(file.toString());
    assertThat(one.get("slot").asText()).isEqualTo("hardship");
    assertThat(one.get("version").asInt()).isEqualTo(1);
    assertThat(one.get("contentType").asText()).isEqualTo("application/pdf");
    assertThat(one.get("uploadedAt").asText()).isEqualTo(EARLIER.toString());

    MockHttpServletResponse content = open(id, file, HousingPrincipals.ACCOMMODATION_STAFF.auth());
    assertThat(content.getStatus()).isEqualTo(200);
    assertThat(content.getContentAsByteArray())
        .isEqualTo("%PDF-1.4 hardship1".getBytes(StandardCharsets.US_ASCII));
    assertThat(content.getContentType()).isEqualTo("application/pdf");
    assertThat(content.getHeader("Content-Disposition")).startsWith("attachment");
    assertThat(content.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(content.getHeader("Cache-Control")).contains("no-store");
  }

  @Test
  @Tag("AC-S2-F13-005-05")
  @Tag("AC-S2-F13-008-05")
  void theListStopsAtTheClosingInstantUntilAnAppealIsPending() {
    UUID intake = openIntake();
    Student student = studentWithoutFiles();
    UUID before = addFile(student.id(), "hardship", EARLIER);
    UUID id = submitted(student, intake).id();
    closeWindow(intake, NOW.minusSeconds(86_400), NOW.plusSeconds(86_400));
    UUID after = addFile(student.id(), "hardship", NOW.minusSeconds(60));

    assertThat(listed(id)).containsExactly(before);
    reject(id, 1, "Thiếu giấy tờ");
    fileAppeal(student, id, "Tôi có giấy tờ");
    assertThat(listed(id)).containsExactly(after);
  }

  @Test
  @Tag("AC-S2-F13-009-02")
  void otherCallersAreRefusedAndOtherFilesAreNotFound() throws Exception {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    UUID own = listed(id).get(0);
    Student other = studentWithoutFiles();
    UUID foreign = addFile(other.id(), "hardship", EARLIER);

    for (RequestPostProcessor caller :
        List.of(student.auth(), other.auth(), HousingPrincipals.housingManager())) {
      assertThat(call(HttpMethod.GET, files(id), null, caller).status()).isEqualTo(403);
      assertThat(open(id, own, caller).getStatus()).isEqualTo(403);
    }
    assertThat(call(HttpMethod.GET, files(id), null, null).status()).isEqualTo(401);

    RequestPostProcessor staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();
    assertThat(open(id, foreign, staff).getStatus()).isEqualTo(404);
    assertThat(open(id, UUID.randomUUID(), staff).getStatus()).isEqualTo(404);
    assertThat(asStaff(HttpMethod.GET, files(UUID.randomUUID()), null).status()).isEqualTo(404);
  }

  private static String files(UUID application) {
    return "/api/applications/" + application + "/evidence";
  }

  private MockHttpServletResponse open(UUID application, UUID file, RequestPostProcessor caller)
      throws Exception {
    return mvc.perform(MockMvcRequestBuilders.get(files(application) + "/" + file).with(caller))
        .andReturn()
        .getResponse();
  }

  private List<UUID> listed(UUID application) {
    List<UUID> ids = new ArrayList<>();
    asStaff(HttpMethod.GET, files(application), null)
        .data()
        .forEach(f -> ids.add(UUID.fromString(f.get("fileId").asText())));
    return ids;
  }
}
