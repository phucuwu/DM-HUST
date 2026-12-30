package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.modules.student.application.home.HomeProfileSummaryResult;
import vn.edu.hust.dmhust.modules.student.application.home.ReadHomeHandler;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T038: the student home (US-S1-F03-006). A fake {@link CurrentRoomProvider} reports an
 * assignment for one chosen account only; with no account chosen it behaves as no provider at all.
 */
@Import(StudentHomeIT.FakeRooms.class)
class StudentHomeIT extends StudentApiIT {

  static final AtomicReference<UUID> ASSIGNED = new AtomicReference<>();

  private static final List<String> studentReads = new ArrayList<>();

  @TestConfiguration(proxyBeanMethods = false)
  static class FakeRooms {
    @Bean
    HibernatePropertiesCustomizer captureStudentReads() {
      StatementInspector inspector =
          sql -> {
            if (sql.contains(" from student ")) {
              studentReads.add(sql);
            }
            return sql;
          };
      return properties ->
          properties.put("hibernate.session_factory.statement_inspector", inspector);
    }

    @Bean
    @Primary
    CurrentRoomProvider fakeRoomProvider() {
      return (account, today) ->
          account.equals(ASSIGNED.get())
              ? Optional.of(new CurrentRoomProvider.CurrentRoom("B1", "B1-305"))
              : Optional.empty();
    }
  }

  @AfterEach
  void noAssignment() {
    ASSIGNED.set(null);
  }

  @Test
  @Tag("AC-S1-F03-006-01")
  void anApprovedStudentWithoutAnAssignmentSeesTheirSummaryAndAnUnassignedRoom() throws Exception {
    Session student = fx.approved("home");

    MockHttpServletResponse response = get("/api/me/home", student);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode home = data(response);
    assertThat(home.at("/profile/fullName").asText()).isEqualTo("Student home");
    assertThat(home.at("/profile/profileStatus").asText()).isEqualTo("APPROVED");
    assertThat(home.at("/room/state").asText()).isEqualTo("UNASSIGNED");
    assertThat(home.get("room").size()).isEqualTo(1);
    assertThat(home.get("adminChangeNotice").isNull()).isTrue();
    assertThat(response.getContentAsString())
        .doesNotContain("building")
        .doesNotContain("rent")
        .doesNotContain("B1-305");
  }

  @Test
  @Tag("AC-S1-F03-006-01")
  void homeReadsOneSummaryEvenWhenTheProfileIsMissing(
      @Autowired StudentProfileReadRepository profiles,
      @Autowired ObjectProvider<CurrentRoomProvider> rooms,
      @Autowired BusinessCalendar calendar,
      @Autowired AuditQuery audit)
      throws Exception {
    Session student = fx.unsubmitted("home-empty");
    assertThat(get("/api/me/home", student).getStatus()).isEqualTo(403);

    // Call the handler directly to exclude the access gate's separate profile status query.
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    student.accountId(),
                    UUID.randomUUID(),
                    Classification.STUDENT,
                    Set.of(),
                    false)));
    ReadHomeHandler handler = new ReadHomeHandler(identity, profiles, rooms, calendar, audit);
    studentReads.clear();
    var home = handler.home();
    assertThat(home.profile()).isEqualTo(new HomeProfileSummaryResult(null, null, "NOT_SUBMITTED"));
    assertThat(home.adminChangeNotice()).isNull();
    assertSingleHomeQuery();

    var profile = StudentFixtures.profile("Student home");
    assertThat(put("/api/me/student-profile", student, profile).getStatus()).isEqualTo(200);
    fx.review(student.accountId(), "approve", null);
    studentReads.clear();
    assertThat(handler.home().profile())
        .isEqualTo(
            new HomeProfileSummaryResult(
                (String) profile.get("studentId"), "Student home", "APPROVED"));
    assertSingleHomeQuery();
  }

  private static void assertSingleHomeQuery() {
    assertThat(studentReads)
        .singleElement()
        .satisfies(sql -> {
          String select = sql.substring(0, sql.indexOf(" from student "));
          assertThat(select.split(",")).hasSize(4);
          assertThat(select)
              .contains("student_id", "full_name", "profile_status", "history_last_viewed_at");
        });
  }

  @Test
  @Tag("AC-S1-F03-006-02")
  @Tag("BR-AUTH-04")
  void anotherStudentsAssignmentOrIdentifierNeverReachesTheHome() throws Exception {
    Session a = fx.approved("home-a");
    Session b = fx.approved("home-b");
    ASSIGNED.set(b.accountId());
    String before = get("/api/me/home", a).getContentAsString();
    assertThat(before).contains("UNASSIGNED").doesNotContain("B1-305");

    String bStudentId = data(get("/api/me/student-profile", b)).get("studentId").asText();
    for (String query : new String[] {"?accountId=" + b.accountId(), "?studentId=" + bStudentId}) {
      MockHttpServletResponse response = get("/api/me/home" + query, a);
      assertThat(response.getStatus()).as(query).isEqualTo(400);
      assertThat(response.getContentAsString())
          .doesNotContain(bStudentId)
          .doesNotContain("Student home-b")
          .doesNotContain("B1-305");
    }
    assertThat(get("/api/me/home", a).getContentAsString()).isEqualTo(before);
  }
}
