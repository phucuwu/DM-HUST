package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.api.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T027: the staff search. Every fixture Student ID starts with this test's own prefix, and
 * every search filters by it, so rows of other tests in the shared database never interfere.
 */
class StudentSearchIT extends StudentApiIT {

  @Autowired AccountLifecycle lifecycle;

  private String prefix;

  @BeforeEach
  void prefix() {
    prefix = "Q" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
  }

  private Session student(
      String suffix, String name, String faculty, String gender, boolean approve) throws Exception {
    Map<String, Object> profile = StudentFixtures.profile(name);
    profile.put("studentId", prefix + suffix);
    profile.put("faculty", faculty);
    profile.put("gender", gender);
    return approve ? fx.approved("search", profile) : fx.pending("search", profile);
  }

  private JsonNode search(String query, Session as) throws Exception {
    MockHttpServletResponse response = get("/api/students?studentId=" + prefix + query, as);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return data(response);
  }

  private static List<String> ids(JsonNode page) {
    List<String> ids = new ArrayList<>();
    page.get("items").forEach(item -> ids.add(item.get("studentId").asText()));
    return ids;
  }

  @Test
  @Tag("AC-S1-F03-003-01")
  @Tag("BR-AUTH-71")
  void filtersCombineWithAndValuesWithOrAndArchivedStudentsNeedTheStatusFilter() throws Exception {
    Session reader = fx.manager();
    student("01", "An Nguyen", "ICT", "MALE", true);
    student("02", "Binh Tran", "ICT", "FEMALE", true);
    student("03", "Chi Le", "Physics", "FEMALE", true);
    Session archived = student("04", "Dung Pham", "ICT", "FEMALE", true);
    lifecycle.deactivate(
        fx.administrator().accountId(), archived.accountId(), "Deactivated in a test");

    assertThat(ids(search("&faculty=ICT&gender=FEMALE", reader))).containsExactly(prefix + "02");
    assertThat(ids(search("&faculty=ICT&faculty=Physics", reader)))
        .containsExactly(prefix + "01", prefix + "02", prefix + "03");
    assertThat(ids(search("&faculty=ICT&accountStatus=INACTIVE", reader)))
        .containsExactly(prefix + "04");
    assertThat(ids(search("&accountStatus=ACTIVE&accountStatus=INACTIVE", reader)))
        .containsExactly(prefix + "01", prefix + "02", prefix + "03", prefix + "04");
    JsonNode paged = search("&size=2&page=1&sort=-studentId", reader);
    assertThat(paged.get("totalElements").asLong()).isEqualTo(3);
    assertThat(paged.get("totalPages").asInt()).isEqualTo(2);
    assertThat(ids(paged)).containsExactly(prefix + "01");
  }

  @Test
  @Tag("AC-S1-F03-003-04")
  void aNameIsFoundWithoutAccentsOrCase() throws Exception {
    student("01", "Nguyễn Văn Đức", "ICT", "MALE", true);
    student("02", "Nguyễn Văn An", "ICT", "MALE", true);
    assertThat(ids(search("&name=nguyen van duc", fx.manager()))).containsExactly(prefix + "01");
    assertThat(ids(search("&name=VĂN Đ", fx.manager()))).containsExactly(prefix + "01");
  }

  @Test
  @Tag("AC-S1-F03-003-05")
  void nothingFoundIsAnEmptyPageNeverNotFound() throws Exception {
    student("01", "Only One", "ICT", "MALE", true);
    JsonNode none = search("&name=nobody", fx.manager());
    assertThat(none.get("items")).isEmpty();
    assertThat(none.get("totalElements").asLong()).isZero();
    JsonNode beyond = search("&page=5", fx.manager());
    assertThat(beyond.get("items")).isEmpty();
    assertThat(beyond.get("totalElements").asLong()).isEqualTo(1);
    assertThat(beyond.get("totalPages").asInt()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F03-003-07")
  void onlySubmittedStudentsInTheStatesTheRoleSeesAreReturned() throws Exception {
    student("01", "Approved One", "ICT", "MALE", true);
    student("02", "Pending Two", "ICT", "MALE", false);
    fx.unsubmitted("search-unsubmitted");
    assertThat(ids(search("", fx.manager()))).containsExactly(prefix + "01", prefix + "02");
    assertThat(ids(search("", fx.staff(RoleCode.ACCOMMODATION_STAFF))))
        .containsExactly(prefix + "01");
    assertThat(ids(search("&profileStatus=PENDING", fx.manager()))).containsExactly(prefix + "02");
    JsonNode everyone = data(get("/api/students?size=100&name=search-unsubmitted", fx.manager()));
    assertThat(everyone.get("items")).isEmpty();
  }

  @Test
  @Tag("AC-S1-F03-003-01")
  void wildcardsInTheInputAreMatchedLiterallyAndAnUnknownSortIsRefused() throws Exception {
    student("01", "Percent 100% Done", "ICT", "MALE", true);
    student("02", "Percent 1000 Done", "ICT", "MALE", true);
    assertThat(ids(search("&name=100%", fx.manager()))).containsExactly(prefix + "01");
    assertThat(ids(search("&name=_", fx.manager()))).isEmpty();
    MockHttpServletResponse sort = get("/api/students?sort=phone", fx.manager());
    assertThat(sort.getStatus()).isEqualTo(400);
    assertThat(code(sort)).isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S1-F03-003-02")
  void financeAndMaintenanceResultsCarryOnlyStudentIdFullNameAndEmail() throws Exception {
    student("01", "Minimal View", "ICT", "MALE", true);
    for (RoleCode role : List.of(RoleCode.FINANCE_STAFF, RoleCode.MAINTENANCE_STAFF)) {
      JsonNode item = search("", fx.staff(role)).get("items").get(0);
      List<String> keys = new ArrayList<>();
      item.fieldNames().forEachRemaining(keys::add);
      assertThat(keys)
          .as(role.name())
          .containsExactly("accountId", "studentId", "fullName", "email");
    }
  }

  @Test
  @Tag("AC-S1-F03-003-06")
  void financeAndMaintenanceCannotFilterByFieldsTheyCannotSee() throws Exception {
    student("01", "Hidden Filters", "ICT", "MALE", true);
    for (RoleCode role : List.of(RoleCode.FINANCE_STAFF, RoleCode.MAINTENANCE_STAFF)) {
      Session reader = fx.staff(role);
      for (String filter :
          List.of(
              "phone=0912",
              "faculty=ICT",
              "program=Computer Science",
              "enrollmentStatus=STUDYING",
              "gender=MALE",
              "accountStatus=ACTIVE")) {
        MockHttpServletResponse response =
            get("/api/students?studentId=" + prefix + "&" + filter, reader);
        assertThat(response.getStatus()).as(role + " " + filter).isEqualTo(403);
        assertThat(response.getContentAsString()).doesNotContain(prefix);
      }
      assertThat(ids(search("&name=hidden", reader))).containsExactly(prefix + "01");
    }
  }
}
